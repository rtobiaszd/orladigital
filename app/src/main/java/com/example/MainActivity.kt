package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.attemptSilentGoogleSignIn
import com.example.data.model.PerfilUsuario
import com.example.ui.OrlaViewModel
import com.example.ui.screens.AmbulanteScreen
import com.example.ui.screens.FiscalScreen
import com.example.ui.screens.SelecaoPerfilScreen
import com.example.ui.screens.VeranistaScreen
import com.example.ui.theme.OrlaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OrlaTheme {
                OrlaDigitalApp()
            }
        }
    }
}

@Composable
fun OrlaDigitalApp(viewModel: OrlaViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val ambulantes by viewModel.ambulantes.collectAsStateWithLifecycle()
    val recentPings by viewModel.recentPings.collectAsStateWithLifecycle()
    val logs by viewModel.logsFiscalizacao.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val publicScanResult by viewModel.publicScanResult.collectAsStateWithLifecycle()
    val publicScanNotFound by viewModel.publicScanNotFound.collectAsStateWithLifecycle()
    val fiscalScanResult by viewModel.fiscalScanResult.collectAsStateWithLifecycle()
    val currentGps by viewModel.currentGps.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        attemptSilentGoogleSignIn(context, credentialManager, scope) {}
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    // Back handling when inside a profile sub-screen returns to profile selection
    if (prefs.perfil != PerfilUsuario.NONE) {
        BackHandler {
            if (fiscalScanResult != null) {
                viewModel.limparResultadoFiscal()
            } else {
                viewModel.selecionarPerfil(PerfilUsuario.NONE)
            }
        }
    }

    when (prefs.perfil) {
        PerfilUsuario.NONE -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { padding ->
                SelecaoPerfilScreen(
                    currentUser = currentUser,
                    ambulantesCount = ambulantes.size,
                    pingsCount = recentPings.size,
                    logsCount = logs.size,
                    isBusy = isBusy,
                    contentPadding = padding,
                    onSelectPerfil = viewModel::selecionarPerfil,
                    onPopularDemo = viewModel::popularDadosDemo,
                    onAuthFeedback = viewModel::showFeedback
                )
            }
        }

        PerfilUsuario.VERANISTA -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { _ ->
                VeranistaScreen(
                    cooldownUntilMs = prefs.cooldownUntilMs,
                    nowMs = nowMs,
                    publicScanResult = publicScanResult,
                    publicScanNotFound = publicScanNotFound,
                    onEnviarPing = viewModel::enviarPingVeranista,
                    onConsultarQr = viewModel::consultarQrPublico,
                    onLimparQr = viewModel::limparConsultaPublica,
                    onTrocarPerfil = { viewModel.selecionarPerfil(PerfilUsuario.NONE) }
                )
            }
        }

        PerfilUsuario.AMBULANTE -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { _ ->
                AmbulanteScreen(
                    ambulantes = ambulantes,
                    activeAmbulanteId = prefs.activeAmbulanteId,
                    recentPings = recentPings,
                    userGps = currentGps,
                    buildClusters = viewModel::agruparPingsEmCelulas,
                    onSelectAmbulante = viewModel::selecionarAmbulanteAtivo,
                    onSimularPing = viewModel::simularPingHeatmap,
                    onRequestGps = viewModel::refreshGpsLocation,
                    onPopularDemo = viewModel::popularDadosDemo,
                    onTrocarPerfil = { viewModel.selecionarPerfil(PerfilUsuario.NONE) }
                )
            }
        }

        PerfilUsuario.FISCAL -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { _ ->
                FiscalScreen(
                    ambulantesCount = ambulantes.size,
                    lastSyncMs = prefs.lastSyncMs,
                    logs = logs,
                    scanResult = fiscalScanResult,
                    isBusy = isBusy,
                    onValidarQr = viewModel::validarQrFiscal,
                    onLimparResultado = viewModel::limparResultadoFiscal,
                    onRegistrarAbordagem = viewModel::registrarAbordagemFiscal,
                    onSincronizarAgora = viewModel::sincronizarAgora,
                    onTrocarPerfil = { viewModel.selecionarPerfil(PerfilUsuario.NONE) }
                )
            }
        }
    }
}
