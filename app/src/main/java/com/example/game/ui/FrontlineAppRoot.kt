package com.example.game.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.core.L10n
import com.example.game.render.FrontlineViewport3D

@Composable
fun FrontlineAppRoot(vm: FrontlineViewModel = viewModel()) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm.glView) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> vm.glView.onPause()
                Lifecycle.Event.ON_RESUME -> vm.glView.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val screen by vm.currentScreen.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val soldiers by vm.soldiers.collectAsStateWithLifecycle()
    val weaponCusts by vm.weaponCustomizations.collectAsStateWithLifecycle()
    val vehicleCusts by vm.vehicleCustomizations.collectAsStateWithLifecycle()
    val history by vm.matchHistory.collectAsStateWithLifecycle()
    val hud by vm.hudSnapshot.collectAsStateWithLifecycle()
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val loading by vm.loadingState.collectAsStateWithLifecycle()
    val postMatch by vm.postMatch.collectAsStateWithLifecycle()
    val viewer by vm.viewerConfig.collectAsStateWithLifecycle()
    val thirdPerson by vm.thirdPerson.collectAsStateWithLifecycle()

    val lang = settings.language
    val activeSoldier = soldiers.firstOrNull { it.id == profile?.activeSoldierId } ?: soldiers.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        FrontlineViewport3D(
            glView = vm.glView,
            modifier = Modifier.fillMaxSize()
        )

        when (screen) {
            AppScreen.FIRST_BOOT -> FirstBootWizardScreen(
                hardware = vm.hardware,
                onComplete = { callsign, chosenLang, gfx, fingerPreset, volume ->
                    vm.completeFirstBoot(callsign, chosenLang, gfx, fingerPreset, volume)
                }
            )

            AppScreen.MAIN_MENU -> MainMenuOverlay(
                lang = lang,
                profile = profile,
                activeSoldier = activeSoldier,
                diagnostics = diagnostics,
                onNavigate = { vm.navigate(it) },
                onQuickPlay = { vm.launchQuickDeploy() },
                onFiringRange = { vm.launchFiringRange() }
            )

            AppScreen.PLAY_SETUP -> PlaySetupScreen(
                lang = lang,
                activeSoldier = activeSoldier,
                onBack = { vm.navigate(AppScreen.MAIN_MENU) },
                onStartMatch = { vm.startMatch(it) }
            )

            AppScreen.CAMPAIGN -> CampaignScreen(
                lang = lang,
                completedMissions = profile?.completedMissions() ?: emptySet(),
                onBack = { vm.navigate(AppScreen.MAIN_MENU) },
                onLaunchMission = { vm.launchCampaignMission(it) }
            )

            AppScreen.OPERATIONS -> OperationsAndLobbiesScreen(
                lang = lang,
                modeTitle = L10n.t(lang, "GRANDES OPERACIONES", "GRAND OPERATIONS"),
                isOperations = true,
                isCoop = false,
                onBack = { vm.navigate(AppScreen.MAIN_MENU) },
                onLaunchOperation = { vm.launchGrandOperation(it) },
                onStartConfig = { vm.startMatch(it) }
            )

            AppScreen.MULTIPLAYER -> OperationsAndLobbiesScreen(
                lang = lang,
                modeTitle = L10n.t(lang, "MULTIJUGADOR Y SALAS", "MULTIPLAYER & LOBBIES"),
                isOperations = false,
                isCoop = false,
                onBack = { vm.navigate(AppScreen.MAIN_MENU) },
                onLaunchOperation = {},
                onStartConfig = { vm.startMatch(it) }
            )

            AppScreen.COOP -> OperationsAndLobbiesScreen(
                lang = lang,
                modeTitle = L10n.t(lang, "MISIONES COOPERATIVAS", "COMBINED ARMS CO-OP"),
                isOperations = false,
                isCoop = true,
                onBack = { vm.navigate(AppScreen.MAIN_MENU) },
                onLaunchOperation = {},
                onStartConfig = { vm.startMatch(it) }
            )

            AppScreen.COMPANY -> CompanyScreen(
                lang = lang,
                soldiers = soldiers,
                activeSoldierId = activeSoldier?.id ?: 0,
                viewer = viewer,
                onUpdateViewer = { vm.updateViewer(it) },
                onSelectActive = { vm.setActiveSoldier(it) },
                onSaveSoldier = { vm.saveSoldier(it) },
                onDeleteSoldier = { vm.deleteSoldier(it) },
                onBack = { vm.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.ARMORY -> ArmoryScreen(
                lang = lang,
                profile = profile,
                customizations = weaponCusts,
                activeSoldier = activeSoldier,
                viewer = viewer,
                onUpdateViewer = { vm.updateViewer(it) },
                onSaveWeaponCust = { vm.saveWeaponCustomization(it) },
                onUnlockWeapon = { id, cost -> vm.unlockWeapon(id, cost) },
                onEquipWeaponToSoldier = { vm.saveSoldier(it) },
                onBack = { vm.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.VEHICLE_HANGAR -> VehicleHangarScreen(
                lang = lang,
                profile = profile,
                customizations = vehicleCusts,
                viewer = viewer,
                onUpdateViewer = { vm.updateViewer(it) },
                onSaveVehicleCust = { vm.saveVehicleCustomization(it) },
                onUnlockVehicle = { id, cost -> vm.unlockVehicle(id, cost) },
                onBack = { vm.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.PROGRESSION -> ProgressionScreen(
                lang = lang,
                profile = profile,
                history = history,
                onBack = { vm.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.SETTINGS -> SettingsScreen(
                lang = lang,
                settings = settings,
                hardware = vm.hardware,
                diagnostics = diagnostics,
                onApplyProfile = { vm.applyGraphicsProfile(it) },
                onUpdateSettings = { vm.updateSettings(it) },
                onOpenHudEditor = { vm.navigate(AppScreen.HUD_EDITOR) },
                onBack = { vm.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.HUD_EDITOR -> HudEditorScreen(
                lang = lang,
                settings = settings,
                onUpdateSettings = { vm.updateSettings(it) },
                onBack = { vm.navigate(AppScreen.SETTINGS) }
            )

            AppScreen.LOADING_MAP -> MapLoadingScreen(
                loading = loading,
                lang = lang
            )

            AppScreen.IN_GAME -> {
                val sim = vm.simulation()
                if (sim != null) {
                    InGameHudOverlay(
                        sim = sim,
                        hud = hud,
                        settings = settings,
                        diagnostics = diagnostics,
                        thirdPerson = thirdPerson,
                        onToggleThirdPerson = { vm.toggleThirdPerson() },
                        onChangeClass = { vm.changeActiveClassInMatch(it) },
                        onIssueSquadOrder = { vm.issueSquadOrder(it) },
                        onCallReinforcement = { vm.callReinforcement(it) },
                        onVibrate = { vm.vibrateImpact() },
                        onQuitMatch = { vm.quitMatchToMenu() }
                    )
                }
            }

            AppScreen.POST_MATCH -> {
                val summary = postMatch
                if (summary != null) {
                    PostMatchScreen(
                        lang = lang,
                        summary = summary,
                        onNextOperationDay = {
                            val op = summary.activeOperation
                            if (op != null && summary.operationDayIndex + 1 < op.days.size) {
                                val carry = if (summary.victory) 40 else -20
                                vm.launchGrandOperation(op, summary.operationDayIndex + 1, carry)
                            }
                        },
                        onPlayAgain = { vm.startMatch(summary.config) },
                        onReturnMenu = { vm.navigate(AppScreen.MAIN_MENU) }
                    )
                }
            }
        }
    }
}
