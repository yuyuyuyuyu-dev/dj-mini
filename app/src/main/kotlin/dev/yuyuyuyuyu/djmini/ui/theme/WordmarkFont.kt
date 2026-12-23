package dev.yuyuyuyuyu.djmini.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import dev.yuyuyuyuyu.djmini.R

private val googleFonts =
    GoogleFont.Provider(
        providerAuthority = "com.google.android.gms.fonts",
        providerPackage = "com.google.android.gms",
        certificates = R.array.google_fonts_certificates,
    )

internal val WordmarkFontFamily =
    FontFamily(
        Font(googleFont = GoogleFont("Space Grotesk"), fontProvider = googleFonts, weight = FontWeight.SemiBold),
    )
