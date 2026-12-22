package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.yuyuyuyuyu.djmini.R

@Composable
internal fun WallpaperColorsSection(
    useWallpaperColors: Boolean,
    onUseWallpaperColorsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier =
                Modifier
                    .toggleable(
                        value = useWallpaperColors,
                        role = Role.Switch,
                        onValueChange = onUseWallpaperColorsChange,
                    )
                    .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SectionTitle(text = stringResource(R.string.wallpaper_colors_title))
                SectionDescription(text = stringResource(R.string.wallpaper_colors_description))
            }
            Switch(
                checked = useWallpaperColors,
                onCheckedChange = null,
            )
        }
    }
}
