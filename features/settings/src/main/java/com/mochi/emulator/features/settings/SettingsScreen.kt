@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mochi.emulator.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ScreenLockLandscape
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FilterFrames
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.ViewComfy
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.ChevronRight
import com.mochi.emulator.features.settings.R
import com.mochi.emulator.designsystem.theme.MochiColors
import com.mochi.emulator.designsystem.theme.mochiColors
import com.mochi.emulator.features.settings.ui.SettingsCategory
import com.mochi.emulator.features.settings.ui.SettingsItem
import com.mochi.emulator.features.settings.ui.SettingsSection

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
) {
    val colors = mochiColors()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colors.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top App Bar
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        fontWeight = FontWeight.W700,
                        fontSize = 22.sp,
                    )
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = { /* Navigate back */ }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainer.copy(alpha = 0.9f),
                    titleContentColor = colors.onSurface,
                )
            )

            // Settings list
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 0.dp),
            ) {
                // General section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_general),
                        icon = Icons.Filled.Settings,
                        color = colors.primary,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_language),
                                subtitle = "English (US)",
                                icon = Icons.Filled.Language,
                                onClick = { /* Language picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_theme),
                                subtitle = "Mochi Dark",
                                icon = Icons.Filled.Palette,
                                onClick = { /* Navigate to themes */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_startup),
                                subtitle = "Home screen",
                                icon = Icons.Filled.Home,
                                onClick = { /* Startup behavior */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_navigation),
                                subtitle = "Bottom navigation",
                                icon = Icons.Filled.Menu,
                                onClick = { /* Navigation style */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_confirm_exit),
                                subtitle = "Ask before exiting",
                                icon = Icons.Filled.HelpOutline,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_keep_screen_on),
                                subtitle = "Keep screen on while playing",
                                icon = Icons.Filled.ScreenLockLandscape,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_show_clock),
                                subtitle = "Show clock in status bar",
                                icon = Icons.Filled.AccessTime,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_animations),
                                subtitle = "Enable UI animations",
                                icon = Icons.Filled.Animation,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_reduce_motion),
                                subtitle = "Minimize animations",
                                icon = Icons.Filled.Speed,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = false,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Emulation section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_emulation),
                        icon = Icons.Filled.Speed,
                        color = colors.secondary,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_emulation_speed),
                                subtitle = "100%",
                                icon = Icons.Filled.Speed,
                                onClick = { /* Speed slider */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_fast_forward),
                                subtitle = "2x speed",
                                icon = Icons.Filled.FastForward,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_fast_forward_speed),
                                subtitle = "2x - 64x",
                                icon = Icons.Filled.FastForward,
                                onClick = { /* Speed selector */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_rewind),
                                subtitle = "Enable rewind feature",
                                icon = Icons.Filled.Replay,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_rewind_buffer),
                                subtitle = "30 seconds",
                                icon = Icons.Filled.Memory,
                                onClick = { /* Buffer size */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_auto_save),
                                subtitle = "Auto save states",
                                icon = Icons.Filled.Save,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_auto_save_interval),
                                subtitle = "Every 5 minutes",
                                icon = Icons.Filled.Timer,
                                onClick = { /* Interval picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_core_options),
                                subtitle = "Per-core advanced options",
                                icon = Icons.Filled.Tune,
                                onClick = { /* Core options */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_per_console),
                                subtitle = "Settings per console",
                                icon = Icons.Filled.Devices,
                                onClick = { /* Per-console settings */ },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Graphics section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_graphics),
                        icon = Icons.Filled.DisplaySettings,
                        color = colors.tertiary,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_resolution),
                                subtitle = "Native (1x)",
                                icon = Icons.Filled.HighQuality,
                                onClick = { /* Resolution picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_aspect_ratio),
                                subtitle = "Original",
                                icon = Icons.Filled.AspectRatio,
                                onClick = { /* Aspect ratio picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_filter),
                                subtitle = "Bilinear",
                                icon = Icons.Filled.FilterFrames,
                                onClick = { /* Filter picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_shader),
                                subtitle = "None",
                                icon = Icons.Filled.Layers,
                                onClick = { /* Shader picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_vsync),
                                subtitle = "Enabled",
                                icon = Icons.Filled.Sync,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_fullscreen),
                                subtitle = "Enabled",
                                icon = Icons.Filled.Fullscreen,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_screen_layout),
                                subtitle = "Auto",
                                icon = Icons.Filled.ViewComfy,
                                onClick = { /* Screen layout picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_swap_screens),
                                subtitle = "Disabled",
                                icon = Icons.Filled.SwapVert,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = false,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_gap_size),
                                subtitle = "0px",
                                icon = Icons.Filled.SpaceBar,
                                onClick = { /* Gap size picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_show_fps),
                                subtitle = "Show FPS counter",
                                icon = Icons.Filled.Speed,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = false,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_show_battery),
                                subtitle = "Show battery in game",
                                icon = Icons.Filled.BatteryFull,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Audio section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_audio),
                        icon = Icons.Filled.VolumeUp,
                        color = Color(0xFFF5D58A), // Warning yellow
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_volume),
                                subtitle = "100%",
                                icon = Icons.Filled.VolumeUp,
                                onClick = { /* Volume slider */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_audio_latency),
                                subtitle = "100ms",
                                icon = Icons.Filled.Timer,
                                onClick = { /* Latency picker */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_audio_interpolation),
                                subtitle = "Enabled",
                                icon = Icons.Filled.GraphicEq,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_audio_high_quality),
                                subtitle = "Enabled",
                                icon = Icons.Filled.HighQuality,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Controls section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_controls),
                        icon = Icons.Filled.Gamepad,
                        color = colors.gameBoyGreen,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_controllers),
                                subtitle = "Manage controllers",
                                icon = Icons.Filled.Bluetooth,
                                onClick = { /* Controllers */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_touch_controls),
                                subtitle = "Customize touch controls",
                                icon = Icons.Filled.TouchApp,
                                onClick = { /* Touch controls */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_controller_profiles),
                                subtitle = "Create and manage profiles",
                                icon = Icons.Filled.Person,
                                onClick = { /* Profiles */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_button_mapping),
                                subtitle = "Remap buttons",
                                icon = Icons.Filled.KeyboardArrowRight,
                                onClick = { /* Button mapping */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_haptic_feedback),
                                subtitle = "Vibrate on button press",
                                icon = Icons.Filled.Vibration,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_analog_deadzone),
                                subtitle = "15%",
                                icon = Icons.Filled.Tune,
                                onClick = { /* Deadzone slider */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_trigger_deadzone),
                                subtitle = "10%",
                                icon = Icons.Filled.Tune,
                                onClick = { /* Trigger deadzone */ },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Saves section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_saves),
                        icon = Icons.Filled.Save,
                        color = colors.gbaPurple,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_save_states),
                                subtitle = "Manage save states",
                                icon = Icons.Filled.Save,
                                onClick = { /* Save states */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_save_ram),
                                subtitle = "Manage battery saves",
                                icon = Icons.Filled.BatteryChargingFull,
                                onClick = { /* Save RAM */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_auto_save_states),
                                subtitle = "Enabled",
                                icon = Icons.Filled.Autorenew,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_quick_save_slot),
                                subtitle = "Slot 1",
                                icon = Icons.Filled.FlashOn,
                                onClick = { /* Quick save slot */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_max_save_states),
                                subtitle = "10 per game",
                                icon = Icons.Filled.Numbers,
                                onClick = { /* Max states */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_import_saves),
                                subtitle = "Import from files",
                                icon = Icons.Filled.FileDownload,
                                onClick = { /* Import */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_export_saves),
                                subtitle = "Export to files",
                                icon = Icons.Filled.FileUpload,
                                onClick = { /* Export */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_cloud_sync),
                                subtitle = "Not configured",
                                icon = Icons.Filled.CloudSync,
                                onClick = { /* Cloud sync */ },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Multiplayer section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_multiplayer),
                        icon = Icons.Filled.Group,
                        color = colors.dsBlue,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_local_multiplayer),
                                subtitle = "Link cable / local wireless",
                                icon = Icons.Filled.Usb,
                                onClick = { /* Local multiplayer */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_link_cable),
                                subtitle = "Enabled",
                                icon = Icons.Filled.Link,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_online_multiplayer),
                                subtitle = "Netplay via server",
                                icon = Icons.Filled.Wifi,
                                onClick = { /* Online multiplayer */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_multiplayer_port),
                                subtitle = "Default (6502)",
                                icon = Icons.Filled.Router,
                                onClick = { /* Port */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_multiplayer_discovery),
                                subtitle = "Auto-discover peers",
                                icon = Icons.Filled.Search,
                                trailing = {
                                    androidx.compose.material3.Switch(
                                        checked = true,
                                        onCheckedChange = { /* Toggle */ },
                                    )
                                },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_create_session),
                                subtitle = "Host a game",
                                icon = Icons.Filled.Add,
                                onClick = { /* Create session */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_join_session),
                                subtitle = "Join a game",
                                icon = Icons.Filled.Login,
                                onClick = { /* Join session */ },
                            ),
                        ),
                        colors = colors
                    )
                }

                // Storage section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_storage),
                        icon = Icons.Filled.Folder,
                        color = colors.ndsRed,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_rom_folders),
                                subtitle = "2 folders configured",
                                icon = Icons.Filled.Folder,
                                onClick = { /* ROM folders */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_save_location),
                                subtitle = "Internal storage / Mochi",
                                icon = Icons.Filled.FolderOpen,
                                onClick = { /* Save location */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_cache_size),
                                subtitle = "45 MB",
                                icon = Icons.Filled.DataUsage,
                                onClick = { /* Cache size */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_clear_cache),
                                subtitle = "Free up space",
                                icon = Icons.Filled.DeleteSweep,
                                onClick = { /* Clear cache */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_backup),
                                subtitle = "Backup all data",
                                icon = Icons.Filled.Backup,
                                onClick = { /* Backup */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_restore),
                                subtitle = "Restore from backup",
                                icon = Icons.Filled.Restore,
                                onClick = { /* Restore */ },
                            ),
                        ),
                        colors = colors
                    )
                }

                // About section
                item {
                    SettingsSection(
                        title = stringResource(R.string.settings_about),
                        icon = Icons.Filled.Info,
                        color = colors.outline,
                        items = listOf(
                            SettingsItem(
                                title = stringResource(R.string.settings_version),
                                subtitle = "1.0.0 (build 1)",
                                icon = Icons.Filled.Tag,
                                onClick = null,
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_licenses),
                                subtitle = "Open source licenses",
                                icon = Icons.Filled.Description,
                                onClick = { /* Licenses */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_credits),
                                subtitle = "Contributors and thanks",
                                icon = Icons.Filled.People,
                                onClick = { /* Credits */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_privacy_policy),
                                subtitle = "Read privacy policy",
                                icon = Icons.Filled.PrivacyTip,
                                onClick = { /* Privacy */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_github),
                                subtitle = "View on GitHub",
                                icon = Icons.Filled.Code,
                                onClick = { /* GitHub */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_report_issue),
                                subtitle = "Report a bug",
                                icon = Icons.Filled.BugReport,
                                onClick = { /* Report issue */ },
                            ),
                            SettingsItem(
                                title = stringResource(R.string.settings_check_updates),
                                subtitle = "Check for updates",
                                icon = Icons.Filled.SystemUpdate,
                                onClick = { /* Check updates */ },
                            ),
                        ),
                        colors = colors
                    )
                }
            }

            // Bottom padding for navigation bar
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(80.dp))
        }
    }
}