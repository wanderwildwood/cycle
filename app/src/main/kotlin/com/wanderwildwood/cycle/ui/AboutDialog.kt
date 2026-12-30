package com.wanderwildwood.cycle.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wanderwildwood.cycle.BuildConfig
import com.wanderwildwood.cycle.R

/**
 * This app's About: only the words and the address. The dialog, its drawers, its one Close button,
 * the Licenses drawer, the links and the llama are the shared HouseAbout.kt, the same in every app.
 */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val data = AboutData(
        title = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
        sections = listOf(
            AboutSection(null, stringResource(R.string.about_what)),
            // Long drawers are told in several short paragraphs (unheaded sections join the drawer
            // above): the About pages turn on whole paragraphs, and one paragraph taller than a page
            // started on the page after its heading, so Privacy opened onto a blank drawer.
            AboutSection(stringResource(R.string.about_privacy_heading), stringResource(R.string.about_privacy_body)),
            AboutSection(null, stringResource(R.string.about_privacy_body_2)),
            AboutSection(null, stringResource(R.string.about_privacy_body_3)),
            AboutSection(null, stringResource(R.string.about_privacy_body_4)),
            AboutSection(null, stringResource(R.string.legal_updated)),
            AboutSection(stringResource(R.string.privacy_who_title), stringResource(R.string.privacy_who)),
            AboutSection(stringResource(R.string.privacy_contact_title), stringResource(R.string.privacy_contact)),
            AboutSection(stringResource(R.string.privacy_rights_title), stringResource(R.string.privacy_rights)),
            AboutSection(null, stringResource(R.string.privacy_rights_2)),
            AboutSection(stringResource(R.string.privacy_basis_title), stringResource(R.string.privacy_basis)),
            AboutSection(null, stringResource(R.string.privacy_kept)),
            AboutSection(null, stringResource(R.string.privacy_home)),
            AboutSection(stringResource(R.string.about_method_heading), stringResource(R.string.about_method_body)),
            AboutSection(null, stringResource(R.string.about_method_body_2)),
            AboutSection(stringResource(R.string.about_medical_heading), stringResource(R.string.about_medical_body)),
            AboutSection(stringResource(R.string.about_terms_heading), stringResource(R.string.about_terms_body)),
            AboutSection(null, stringResource(R.string.about_terms_body_2)),
            AboutSection(null, stringResource(R.string.legal_updated)),
            AboutSection(stringResource(R.string.about_open_source_heading), stringResource(R.string.about_open_source_body)),
        ),
        sourceUrl = SOURCE_URL,
    )
    val labels = AboutLabels(
        close = stringResource(R.string.about_close),
        licences = stringResource(R.string.licences_title),
        feedTheLlamas = stringResource(R.string.about_feed_llamas),
        noBrowser = { address -> context.getString(R.string.about_no_browser_address, address) },
        writeTo = { address -> context.getString(R.string.about_write_to, address) },
        noMailApp = { address -> context.getString(R.string.about_no_mail_app, address) },
        openDrawer = { heading -> context.getString(R.string.about_open_drawer, heading) },
        closeDrawer = { heading -> context.getString(R.string.about_close_drawer, heading) },
        contact = stringResource(R.string.about_contact_head),
        links = stringResource(R.string.about_links_head),
    )
    HouseAboutDialog(data, labels, R.drawable.llama, onDismiss)
}
