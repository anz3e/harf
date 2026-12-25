/*
 * Copyright (C) 2012 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.futo.inputmethod.latin;

import android.content.Context;
import android.provider.ContactsContract.Contacts;

import org.futo.inputmethod.annotations.ExternallyReferenced;
import org.futo.inputmethod.latin.ContactsManager.ContactsChangedListener;
import org.futo.inputmethod.latin.common.FileUtils;
import org.futo.inputmethod.latin.common.StringUtils;
import org.futo.inputmethod.latin.utils.ExecutorUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

import javax.annotation.Nullable;

/**
 * The names in the phone's contacts as a dictionary. Only created while {@link ContactNames}
 * allows it. It is kept out of Android's backups and deleted when the setting is switched off.
 */
public class ContactsBinaryDictionary extends ExpandableBinaryDictionary
        implements ContactsChangedListener {
    private static final String NAME = "contacts";

    /** Languages whose dictionary was made from the contacts since the app started. */
    private static final HashSet<Locale> sUpToDateLocales = new HashSet<>();

    private final boolean mUseFirstLastBigrams;
    private final ContactsManager mContactsManager;

    protected ContactsBinaryDictionary(final Context context, final Locale locale,
            final File dictFile) {
        super(context, getDictName(NAME, locale, dictFile), locale, Dictionary.TYPE_CONTACTS,
                dictFile);
        mUseFirstLastBigrams = ContactsDictionaryUtils.useFirstLastBigramsForLocale(locale);
        mContactsManager = new ContactsManager(context);
        mContactsManager.registerForUpdates(this /* listener */);
        // The stored one may have missed changes while the keyboard wasn't running.
        synchronized (sUpToDateLocales) {
            if (sUpToDateLocales.add(locale)) setNeedsToRecreate();
        }
        reloadDictionaryIfRequired();
    }

    // Note: This method is called by {@link DictionaryFacilitator} using Java reflection.
    @ExternallyReferenced
    public static ContactsBinaryDictionary getDictionary(final Context context,
            final Locale locale, final File dictFile, final String dictNamePrefix,
            @Nullable final String account) {
        final File file = dictFile != null ? dictFile : new File(context.getNoBackupFilesDir(),
                getDictName(dictNamePrefix + NAME, locale, null) + DICT_FILE_EXTENSION);
        return new ContactsBinaryDictionary(context, locale, file);
    }

    /** Deletes what was stored of the contacts, after any dictionary still open is closed. */
    static void deleteStored(final Context context) {
        synchronized (sUpToDateLocales) {
            sUpToDateLocales.clear();
        }
        ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD).execute(() -> {
            // Switched back on in the meantime.
            if (ContactNames.isAllowed(context)) return;
            final File[] files = context.getNoBackupFilesDir().listFiles();
            if (files == null) return;
            for (final File file : files) {
                if (file.getName().contains(NAME + ".")
                        && file.getName().endsWith(DICT_FILE_EXTENSION)) {
                    FileUtils.deleteRecursively(file);
                }
            }
        });
    }

    @Override
    public synchronized void close() {
        mContactsManager.close();
        super.close();
    }

    @Override
    public void loadInitialContentsLocked() {
        final ArrayList<String> names = mContactsManager.getValidNames(Contacts.CONTENT_URI);
        for (final String name : names) {
            addNameLocked(name);
        }
        mContactsManager.updateLocalState(names);
    }

    /** Adds the words of a name ("first", "last"), each one likely after the one before it. */
    private void addNameLocked(final String name) {
        final int len = name.length();
        NgramContext ngramContext = NgramContext.getEmptyPrevWordsContext(
                BinaryDictionary.MAX_PREV_WORD_COUNT_FOR_N_GRAM);
        int i = 0;
        while (i < len) {
            final int codePoint = name.codePointAt(i);
            if (!Character.isLetter(codePoint)) {
                i += Character.charCount(codePoint);
                continue;
            }
            final int end = Math.min(len,
                    ContactsDictionaryUtils.getWordEndPosition(name, len, i));
            final String word = name.substring(i, end);
            i = end;
            // Single letters are initials.
            final int wordLen = StringUtils.codePointCount(word);
            if (wordLen <= 1 || wordLen > MAX_WORD_LENGTH) continue;

            runGCIfRequiredLocked(true /* mindsBlockByGC */);
            addUnigramLocked(word, ContactsDictionaryConstants.FREQUENCY_FOR_CONTACTS,
                    null /* shortcut */, 0 /* shortcutFreq */, false /* isNotAWord */,
                    false /* isPossiblyOffensive */, BinaryDictionary.NOT_A_VALID_TIMESTAMP);
            if (ngramContext.isValid() && mUseFirstLastBigrams) {
                runGCIfRequiredLocked(true /* mindsBlockByGC */);
                addNgramEntryLocked(ngramContext, word,
                        ContactsDictionaryConstants.FREQUENCY_FOR_CONTACTS_BIGRAM,
                        BinaryDictionary.NOT_A_VALID_TIMESTAMP);
            }
            ngramContext = ngramContext.getNextNgramContext(new NgramContext.WordInfo(word));
        }
    }

    @Override
    public void onContactsChange() {
        setNeedsToRecreate();
    }
}
