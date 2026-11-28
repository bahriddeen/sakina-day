package uz.sakina.notes.ui

import android.content.res.Resources
import uz.sakina.R
import uz.sakina.notes.doc.WelcomeTexts

/** The welcome note's words from [res]; pass a screen's resources, which carry the app's language on every Android. */
fun welcomeTexts(res: Resources): WelcomeTexts {
    fun s(id: Int) = res.getString(id)
    return WelcomeTexts(
        title = s(R.string.notes_welcome_title),
        intro = s(R.string.notes_welcome_intro),
        checklists = s(R.string.notes_welcome_checklists),
        checkOpen = s(R.string.notes_welcome_check_open),
        checkTick = s(R.string.notes_welcome_check_tick),
        checkAdd = s(R.string.notes_welcome_check_add),
        style = s(R.string.notes_welcome_style),
        styleHow = s(R.string.notes_welcome_style_how),
        bold = s(R.string.notes_bold),
        italic = s(R.string.notes_italic),
        underline = s(R.string.notes_underline),
        strike = s(R.string.notes_strike),
        highlight = s(R.string.notes_highlight),
        colour = s(R.string.notes_welcome_colour),
        lists = s(R.string.notes_welcome_lists),
        listsHow = s(R.string.notes_welcome_lists_how),
        bulleted = s(R.string.notes_welcome_bullet),
        numbered = s(R.string.notes_welcome_numbered),
        quote = s(R.string.notes_welcome_quote),
        maths = s(R.string.notes_welcome_maths),
        mathsHow = s(R.string.notes_welcome_maths_how),
        bread = s(R.string.notes_math_bread),
        milk = s(R.string.notes_math_milk),
        mathsEnter = s(R.string.notes_welcome_maths_enter),
        media = s(R.string.notes_welcome_media),
        mediaHow = s(R.string.notes_welcome_media_how),
        mediaPhoto = s(R.string.notes_welcome_media_photo),
        tidy = s(R.string.notes_welcome_tidy),
        tidySwipe = s(R.string.notes_welcome_tidy_swipe),
        tidyFolders = s(R.string.notes_welcome_tidy_folders),
        tidyMore = s(R.string.notes_welcome_tidy_more),
    )
}
