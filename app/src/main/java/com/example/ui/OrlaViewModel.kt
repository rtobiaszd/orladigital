package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.OrlaPrefsState
import com.example.data.local.UserPreferences
import com.example.data.model.AmbulanteEntity
import com.example.data.model.CategoriaOrla
import com.example.data.model.HeatmapCluster
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.OrlaConstants
import com.example.data.model.PerfilUsuario
import com.example.data.model.PingDemandaEntity
import com.example.data.model.StatusFiscalizacao
import com.example.data.model.ValidacaoQrResult
import com.example.data.repository.OrlaRepository
import com.example.data.sync.SyncLogsWorker
import com.example.util.LocationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.random.Random

class OrlaViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = OrlaRepository(appContext)
    private val prefs = UserPreferences(appContext)

    private val _currentUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        _currentUser.value = auth.currentUser
    }

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    init {
        Firebase.auth.addAuthStateListener(authListener)
        // Live ticker every second for 15-min cooldown countdown
        viewModelScope.launch {
            while (true) {
                _nowMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        Firebase.auth.removeAuthStateListener(authListener)
    }

    val prefsState: StateFlow<OrlaPrefsState> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OrlaPrefsState())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ambulantes: StateFlow<List<AmbulanteEntity>> = prefsState
        .map { it.municipioId }
        .flatMapLatest { municipioId -> repository.observeAmbulantes(municipioId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val recentPings: StateFlow<List<PingDemandaEntity>> = prefsState
        .map { it.municipioId }
        .flatMapLatest { municipioId ->
            repository.observeRecentPings(municipioId, System.currentTimeMillis())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val logsFiscalizacao: StateFlow<List<LogFiscalizacaoEntity>> = prefsState
        .map { it.municipioId }
        .flatMapLatest { municipioId -> repository.observeLogs(municipioId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _publicScanResult = MutableStateFlow<AmbulanteEntity?>(null)
    val publicScanResult: StateFlow<AmbulanteEntity?> = _publicScanResult.asStateFlow()

    private val _publicScanNotFound = MutableStateFlow<String?>(null)
    val publicScanNotFound: StateFlow<String?> = _publicScanNotFound.asStateFlow()

    private val _fiscalScanResult = MutableStateFlow<ValidacaoQrResult?>(null)
    val fiscalScanResult: StateFlow<ValidacaoQrResult?> = _fiscalScanResult.asStateFlow()

    private val _currentGps = MutableStateFlow<com.example.util.GeoPointResult?>(null)
    val currentGps: StateFlow<com.example.util.GeoPointResult?> = _currentGps.asStateFlow()

    fun refreshGpsLocation() {
        viewModelScope.launch {
            _currentGps.value = LocationHelper.getCurrentOrDefaultLocation(appContext)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(msg: String) {
        _feedbackMessage.value = msg
    }

    fun selecionarPerfil(perfil: PerfilUsuario) {
        viewModelScope.launch {
            prefs.setPerfil(perfil)
        }
    }

    fun selecionarAmbulanteAtivo(id: String) {
        viewModelScope.launch {
            prefs.setActiveAmbulanteId(id)
        }
    }

    fun popularDadosDemo() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.popularDadosDemo(
                municipioId = prefsState.value.municipioId,
                currentUid = _currentUser.value?.uid
            )
            _isBusy.value = false
            val cloud = res.getOrDefault(false)
            _feedbackMessage.value = if (cloud) {
                "Demo criado no Room local e sincronizado com o Firestore!"
            } else {
                "Demo criado localmente: 2 ambulantes (1 regular, 1 vencido) e 3 pings em Matinhos/PR."
            }
        }
    }

    fun enviarPingVeranista(categoria: CategoriaOrla, referencia: String) {
        val remaining = prefsState.value.cooldownUntilMs - System.currentTimeMillis()
        if (remaining > 0L) {
            _feedbackMessage.value = "Aguarde o fim do cooldown de 15 min para enviar novo pedido."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val loc = LocationHelper.getCurrentOrDefaultLocation(appContext)
            val res = repository.enviarPingDemanda(
                municipioId = prefsState.value.municipioId,
                categoria = categoria,
                referencia = referencia,
                lat = loc.lat,
                lng = loc.lng,
                userUid = _currentUser.value?.uid,
                applyCooldown = true
            )
            _isBusy.value = false
            val synced = res.getOrDefault(false)
            val locLabel = if (loc.isRealGps) "GPS real" else "Matinhos/PR padrão"
            _feedbackMessage.value = if (synced) {
                "Pedido de ${categoria.label} enviado ($locLabel) e salvo na nuvem!"
            } else {
                "Pedido de ${categoria.label} registrado ($locLabel). Cooldown de 15 min ativado."
            }
        }
    }

    fun simularPingHeatmap(categoria: CategoriaOrla) {
        viewModelScope.launch {
            val jitterLat = (Random.nextDouble(-0.0005, 0.0005))
            val jitterLng = (Random.nextDouble(-0.0004, 0.0004))
            val refs = listOf("Guarda-sol amarelo", "Próximo à guarita", "Cadeira vermelha", "Barraca do surf")
            repository.enviarPingDemanda(
                municipioId = prefsState.value.municipioId,
                categoria = categoria,
                referencia = refs.random(),
                lat = OrlaConstants.DEFAULT_LAT + jitterLat,
                lng = OrlaConstants.DEFAULT_LNG + jitterLng,
                userUid = _currentUser.value?.uid,
                applyCooldown = false
            )
            _feedbackMessage.value = "Novo ping de ${categoria.label} adicionado ao mapa de calor!"
        }
    }

    fun consultarQrPublico(tokenQr: String) {
        viewModelScope.launch {
            val found = repository.findAmbulanteByToken(tokenQr)
            if (found != null) {
                _publicScanResult.value = found
                _publicScanNotFound.value = null
            } else {
                _publicScanResult.value = null
                _publicScanNotFound.value = tokenQr
            }
        }
    }

    fun limparConsultaPublica() {
        _publicScanResult.value = null
        _publicScanNotFound.value = null
    }

    fun validarQrFiscal(tokenQr: String) {
        viewModelScope.launch {
            _fiscalScanResult.value = repository.validarQrOffline(tokenQr)
        }
    }

    fun limparResultadoFiscal() {
        _fiscalScanResult.value = null
    }

    fun registrarAbordagemFiscal(
        ambulanteId: String,
        tokenQr: String,
        status: StatusFiscalizacao,
        observacao: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val loc = LocationHelper.getCurrentOrDefaultLocation(appContext)
            repository.registrarAbordagem(
                municipioId = prefsState.value.municipioId,
                ambulanteId = ambulanteId,
                tokenQr = tokenQr,
                status = status,
                observacao = observacao,
                lat = loc.lat,
                lng = loc.lng,
                fiscalUid = _currentUser.value?.uid
            )
            SyncLogsWorker.enqueue(appContext)
            _isBusy.value = false
            _feedbackMessage.value = "Abordagem ($status) salva no Room e enfileirada no WorkManager."
            _fiscalScanResult.value = null
        }
    }

    fun sincronizarAgora() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncFromCloud(prefsState.value.municipioId)
            _isBusy.value = false
            _feedbackMessage.value = res.fold(
                onSuccess = { "Sincronização concluída: $it" },
                onFailure = { it.localizedMessage ?: "Modo offline: usando cache local do Room." }
            )
            if (_currentUser.value != null) {
                SyncLogsWorker.enqueue(appContext)
            }
        }
    }

    fun agruparPingsEmCelulas(
        pings: List<PingDemandaEntity>,
        categoriaFiltro: String?
    ): List<HeatmapCluster> {
        val windowStart = System.currentTimeMillis() - OrlaConstants.HEATMAP_WINDOW_MS
        val filtered = pings.filter { ping ->
            ping.criado_em_ms >= windowStart &&
                (categoriaFiltro.isNullOrBlank() || ping.categoria.equals(categoriaFiltro, ignoreCase = true))
        }
        return filtered.groupBy { ping ->
            val latIdx = floor(ping.lat / OrlaConstants.CELL_SIZE_LAT_DEG).toLong()
            val lngIdx = floor(ping.lng / OrlaConstants.CELL_SIZE_LNG_DEG).toLong()
            "${latIdx}_$lngIdx"
        }.map { (key, list) ->
            val avgLat = list.map { it.lat }.average()
            val avgLng = list.map { it.lng }.average()
            val catCounts = list.groupingBy { it.categoria }.eachCount()
            val refs = list.map { it.referencia }.filter { it.isNotBlank() }.distinct().take(4)
            HeatmapCluster(
                cellKey = key,
                lat = avgLat,
                lng = avgLng,
                count = list.size,
                categorias = catCounts,
                referencias = refs
            )
        }.sortedByDescending { it.count }
    }
}
