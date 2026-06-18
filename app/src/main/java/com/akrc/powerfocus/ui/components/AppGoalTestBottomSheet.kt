package com.akrc.powerfocus.ui.components

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akrc.powerfocus.data.preferences.UserPreferences
import com.akrc.powerfocus.data.preferences.UserPreferencesRepository
import com.akrc.powerfocus.service.AppGoalOverlayActivity
import com.akrc.powerfocus.ui.components.focus.AppPickerBottomSheet
import com.akrc.powerfocus.ui.viewmodel.FocusViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppGoalTestBottomSheet(
    onDismiss: () -> Unit,
    focusViewModel: FocusViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState()
    
    var showAppPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Debug & Test",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Select a scenario to test the full screen goal caller UI.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            val options = listOf(
                Triple("Test with PowerFocus", "Single app scenario using the current app", Icons.Outlined.FilterCenterFocus) to {
                    scope.launch {
                        AppGoalOverlayActivity.start(context, listOf(context.packageName))
                        sheetState.hide()
                        onDismiss()
                    }
                    Unit
                },
                Triple("Test with selected app", "Pick an app to test the overlay", Icons.Outlined.AppRegistration) to {
                    showAppPicker = true
                },
                Triple("Test more than 2 Apps", "Multiple apps scenario (PowerFocus, Settings, and Phone)", Icons.Outlined.Apps) to {
                    scope.launch {
                        AppGoalOverlayActivity.start(
                            context, 
                            listOf(context.packageName, "com.android.settings", "com.android.phone")
                        )
                        sheetState.hide()
                        onDismiss()
                    }
                    Unit
                }
            )

            options.forEachIndexed { index, (info, onClick) ->
                val (title, description, icon) = info
                val isFirst = index == 0
                val isLast = index == options.size - 1
                
                val shape = RoundedCornerShape(
                    topStart = if (isFirst) 24.dp else 8.dp,
                    topEnd = if (isFirst) 24.dp else 8.dp,
                    bottomStart = if (isLast) 24.dp else 8.dp,
                    bottomEnd = if (isLast) 24.dp else 8.dp
                )

                Surface(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                
                if (!isLast) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }

    if (showAppPicker) {
        val uiState by focusViewModel.uiState.collectAsState()
        AppPickerBottomSheet(
            uiState = uiState,
            title = "Select App to Test Overlay",
            onDismiss = { showAppPicker = false },
            onAppSelected = { app ->
                scope.launch {
                    AppGoalOverlayActivity.start(context, listOf(app.packageName))
                    showAppPicker = false
                    sheetState.hide()
                    onDismiss()
                }
            },
            onSearchQueryChange = { focusViewModel.onSearchQueryChange(it) }
        )
    }
}

