package org.futo.inputmethod.latin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.futo.inputmethod.latin.utils.ExecutorUtils;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ExpandableBinaryDictionaryBatchUpdateTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private ScheduledExecutorService testExecutor;

    @After
    public void tearDown() throws InterruptedException {
        ExecutorUtils.setExecutorServiceForTests(null);
        if (testExecutor != null) {
            testExecutor.shutdownNow();
            testExecutor.awaitTermination(5, TimeUnit.SECONDS);
            testExecutor = null;
        }
    }

    private ScheduledExecutorService installSingleThreadTestExecutor() {
        testExecutor = Executors.newSingleThreadScheduledExecutor();
        ExecutorUtils.setExecutorServiceForTests(testExecutor);
        return testExecutor;
    }

    private static final class FakeExpandableBinaryDictionary extends ExpandableBinaryDictionary {
        volatile boolean loaded = false;
        volatile boolean loadedWhenBatchQueried = false;
        volatile int createCalls = 0;
        volatile int loadCalls = 0;
        volatile int closeCalls = 0;
        private final File dictFile;

        FakeExpandableBinaryDictionary(final File dictFile) {
            super(null /* context */, "test_user_history", Locale.ENGLISH,
                    Dictionary.TYPE_USER_HISTORY, dictFile);
            this.dictFile = dictFile;
        }

        @Override
        protected void loadInitialContentsLocked() {
            // No-op.
        }

        @Override
        void createNewDictionaryLocked() {
            createCalls++;
            try {
                dictFile.createNewFile();
            } catch (final IOException e) {
                throw new RuntimeException(e);
            }
            loaded = true;
        }

        @Override
        void loadBinaryDictionaryLocked() {
            loadCalls++;
            loaded = true;
        }

        @Override
        void closeBinaryDictionary() {
            closeCalls++;
            loaded = false;
        }

        @Override
        BinaryDictionary getBinaryDictionary() {
            loadedWhenBatchQueried = loaded;
            return null;
        }
    }

    @Test
    public void batchUpdateWaitsForQueuedColdStartReload() throws Exception {
        final ScheduledExecutorService executor = installSingleThreadTestExecutor();
        final File dictFile = new File(tempFolder.getRoot(), "cold_start.dict");
        final FakeExpandableBinaryDictionary dict = new FakeExpandableBinaryDictionary(dictFile);

        final CountDownLatch executorBlocked = new CountDownLatch(1);
        final CountDownLatch allowReload = new CountDownLatch(1);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                executorBlocked.countDown();
                try {
                    allowReload.await(5, TimeUnit.SECONDS);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        assertTrue(executorBlocked.await(5, TimeUnit.SECONDS));

        // Simulates UserHistoryDictionary constructor queuing async reload before first import.
        dict.reloadDictionaryIfRequired();

        // Release the executor shortly after batchUpdateEntriesForWords is entered.
        final Thread releaser = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(50);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                allowReload.countDown();
            }
        });
        releaser.start();

        final List<ExpandableBinaryDictionary.BatchWordEntry> entries = Collections.singletonList(
                new ExpandableBinaryDictionary.BatchWordEntry(
                        NgramContext.EMPTY_PREV_WORDS_INFO, "salam", 3));
        dict.batchUpdateEntriesForWords(entries, true, 1_700_000_000);
        releaser.join(5_000);

        assertTrue("Expected cold-start reload to complete before batch update queried dictionary",
                dict.loadedWhenBatchQueried);
        assertTrue("Expected dictionary creation to have run", dict.createCalls >= 1);
    }

    @Test
    public void batchUpdateReloadsAfterQueuedClose() throws Exception {
        final ScheduledExecutorService executor = installSingleThreadTestExecutor();
        final File dictFile = tempFolder.newFile("existing.dict");
        final FakeExpandableBinaryDictionary dict = new FakeExpandableBinaryDictionary(dictFile);
        dict.loaded = true;

        final CountDownLatch executorBlocked = new CountDownLatch(1);
        final CountDownLatch allowClose = new CountDownLatch(1);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                executorBlocked.countDown();
                try {
                    allowClose.await(5, TimeUnit.SECONDS);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        assertTrue(executorBlocked.await(5, TimeUnit.SECONDS));

        dict.close();

        final Thread releaser = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(50);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                allowClose.countDown();
            }
        });
        releaser.start();

        final List<ExpandableBinaryDictionary.BatchWordEntry> entries = Collections.singletonList(
                new ExpandableBinaryDictionary.BatchWordEntry(
                        new NgramContext(new NgramContext.WordInfo("kya")), "haal", 2));
        dict.batchUpdateEntriesForWords(entries, true, 1_700_000_000);
        releaser.join(5_000);

        assertEquals(1, dict.closeCalls);
        assertTrue("Expected reload after queued close before batch update", dict.loadCalls >= 1);
        assertTrue("Expected dictionary to be loaded when batch update ran",
                dict.loadedWhenBatchQueried);
    }

    @Test
    public void emptyBatchReturnsNoOpWithoutLoading() throws Exception {
        installSingleThreadTestExecutor();
        final File dictFile = new File(tempFolder.getRoot(), "empty.dict");
        final FakeExpandableBinaryDictionary dict = new FakeExpandableBinaryDictionary(dictFile);

        final ExpandableBinaryDictionary.BatchUpdateResult result =
                dict.batchUpdateEntriesForWords(Collections.emptyList(), true, 1_700_000_000);

        assertEquals(0, result.unigramsInserted);
        assertEquals(0, result.bigramsInserted);
        assertFalse(result.flushed);
        assertEquals(0, dict.createCalls);
    }

    @Test
    public void snapshotAndRestoreRoundTripExistingDictFile() throws Exception {
        installSingleThreadTestExecutor();
        final File dictFile = new File(tempFolder.getRoot(), "user_history.dict");
        Files.write(dictFile.toPath(), "before-import".getBytes(StandardCharsets.UTF_8));
        final File backupDir = new File(tempFolder.getRoot(), "backup_existing");
        final FakeExpandableBinaryDictionary dict = new FakeExpandableBinaryDictionary(dictFile);

        assertTrue(dict.snapshotToDirectory(backupDir));
        assertTrue(new File(backupDir, "dict").isFile());

        Files.write(dictFile.toPath(), "after-import".getBytes(StandardCharsets.UTF_8));
        assertTrue(dict.restoreFromDirectory(backupDir));
        assertEquals("before-import",
                new String(Files.readAllBytes(dictFile.toPath()), StandardCharsets.UTF_8));
        assertTrue(dict.loadCalls >= 1);
        assertTrue(dict.loaded);
    }

    @Test
    public void snapshotAndRestoreMissingDictUsesEmptyMarkerAndRecreates() throws Exception {
        installSingleThreadTestExecutor();
        final File dictFile = new File(tempFolder.getRoot(), "fresh_history.dict");
        final File backupDir = new File(tempFolder.getRoot(), "backup_empty");
        final FakeExpandableBinaryDictionary dict = new FakeExpandableBinaryDictionary(dictFile);

        assertTrue(dict.snapshotToDirectory(backupDir));
        assertTrue(new File(backupDir, "empty.marker").isFile());

        Files.write(dictFile.toPath(), "imported-junk".getBytes(StandardCharsets.UTF_8));
        assertTrue(dict.restoreFromDirectory(backupDir));
        assertEquals(1, dict.createCalls);
        assertTrue(dictFile.exists());
        assertEquals(0L, dictFile.length());
    }
}
