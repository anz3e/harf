package org.futo.inputmethod.latin.uix.settings.pages.modelmanager

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.runBlocking
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.xlm.ModelPaths
import java.io.File


/** Deletes the file, and if a language was using it, moves that language to another file it has. */
private suspend fun ModelPaths.deleteAndPickAnother(context: Context, file: File) {
    val orphaned = getModelOptions(context)
        .filterValues { it.path.absolutePath == file.absolutePath }.keys

    file.delete()

    if(orphaned.isNotEmpty()) {
        val remaining = getModels(context).mapNotNull { it.loadDetails() }.filter { !it.isUnsupported() }
        orphaned.forEach { language ->
            remaining.firstOrNull { it.supportsLanguage(language) }?.let {
                updateModelOption(context, language, File(it.path))
            }
        }
    }

    signalReloadModels()
}

@Preview
@Composable
fun ModelDeleteConfirmScreen(path: File = File("/example"), navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    AlertDialog(
        icon = {
            Icon(Icons.Filled.Warning, contentDescription = "Error")
        },
        title = {
            Text(text = "Delete \"${path.nameWithoutExtension}\"?")
        },
        text = {
            Text(text = "Delete this file from the phone? You can't undo this. If it learned from your typing, that is lost too.")
        },
        onDismissRequest = {
            navController.navigateUp()
        },
        confirmButton = {
            TextButton(
                onClick = {
                    runBlocking { ModelPaths.deleteAndPickAnother(context, path) }
                    navController.navigateUp()
                }
            ) {
                Text(stringResource(R.string.spoken_description_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    navController.navigateUp()
                }
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Preview
@Composable
fun PrivateModelExportConfirmation(path: File = File("/example"), navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    AlertDialog(
        icon = {
            Icon(Icons.Filled.Warning, contentDescription = "Error")
        },
        title = {
            Text(text = "PRIVACY WARNING - \"${path.nameWithoutExtension}\"")
        },
        text = {
            Text(text = "This model has been tainted with your personal data through finetuning. If you share the exported file, others may be able to reconstruct things you've typed.\n\nExporting is intended for transferring between devices or backup. We do not recommend sharing the exported file with other people.")
        },
        onDismissRequest = {
            navController.navigateUp()
        },
        confirmButton = {
            TextButton(
                onClick = {
                    navController.navigateUp()
                    triggerModelExport(context, path)
                }
            ) {
                Text("I understand")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    navController.navigateUp()
                }
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
