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
import com.example.util.GeoPointResult
import com.example.util.GpsStatus
import com.example.util.LocationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.floor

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

    private val _currentGps = MutableStateFlow<GeoPointResult?>(null)
    val currentGps: StateFlow<GeoPointResult?> = _currentGps.asStateFlow()

    private val _gpsStatus = MutableStateFlow(GpsStatus.INITIALIZING)
    val gpsStatus: StateFlow<GpsStatus> = _gpsStatus.asStateFlow()

    private var gpsJob: Job? = null

    init {
        Firebase.auth.addAuthStateListener(authListener)
        // Live ticker every second for 15-min cooldown countdown and sliding heatmap window
        viewModelScope.launch {
            while (true) {
                _nowMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
        startGpsTrackingIfPermitted()
    }

    override fun onCleared() {
        super.onCleared()
        gpsJob?.cancel()
        Firebase.auth.removeAuthStateListener(authListener)
    }

    val prefsState: StateFlow<OrlaPrefsState> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OrlaPrefsState())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ambulantes: StateFlow<List<AmbulanteEntity>> = prefsState
        .map { it.municipioId }
        .distinctUntilChanged()
        .flatMapLatest { municipioId -> repository.observeAmbulantes(municipioId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val recentPings: StateFlow<List<PingDemandaEntity>> = prefsState
        .map { it.municipioId }
        .distinctUntilChanged()
        .flatMapLatest { municipioId ->
            repository.observeRecentPings(municipioId, System.currentTimeMillis())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val logsFiscalizacao: StateFlow<List<LogFiscalizacaoEntity>> = prefsState
        .map { it.municipioId }
        .distinctUntilChanged()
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

    fun startGpsTrackingIfPermitted() {
        if (!LocationHelper.hasLocationPermission(appContext)) {
            _gpsStatus.value = GpsStatus.PERMISSION_REQUIRED
            return
        }
        if (!LocationHelper.isLocationEnabled(appContext)) {
            _gpsStatus.value = GpsStatus.GPS_DISABLED
            return
        }
        if (gpsJob?.isActive == true) return
        _gpsStatus.value = if (_currentGps.value == null) GpsStatus.SEARCHING else GpsStatus.ACTIVE
        gpsJob = viewModelScope.launch {
            LocationHelper.locationUpdatesFlow(appContext).collect { loc ->
                _currentGps.value = loc
                _gpsStatus.value = GpsStatus.ACTIVE
            }
        }
    }

    fun refreshGpsLocation() {
        if (!LocationHelper.hasLocationPermission(appContext)) {
            _gpsStatus.value = GpsStatus.PERMISSION_REQUIRED
            return
        }
        if (!LocationHelper.isLocationEnabled(appContext)) {
            _gpsStatus.value = GpsStatus.GPS_DISABLED
            _feedbackMessage.value = "Ative o GPS/Localização nas configurações do aparelho."
            return
        }
        startGpsTrackingIfPermitted()
        viewModelScope.launch {
            if (_currentGps.value == null) _gpsStatus.value = GpsStatus.SEARCHING
            val loc = LocationHelper.getRealLocation(appContext)
            if (loc != null) {
                _currentGps.value = loc
                _gpsStatus.value = GpsStatus.ACTIVE
            } else if (_currentGps.value == null) {
                _gpsStatus.value = GpsStatus.UNAVAILABLE
            }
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

    fun enviarPingVeranista(categoria: CategoriaOrla, referencia: String) {
        val remaining = prefsState.value.cooldownUntilMs - System.currentTimeMillis()
        if (remaining > 0L) {
            _feedbackMessage.value = "Aguarde o fim do cooldown de 15 min para enviar novo pedido."
            return
        }
        if (!LocationHelper.hasLocationPermission(appContext)) {
            _gpsStatus.value = GpsStatus.PERMISSION_REQUIRED
            _feedbackMessage.value = "Permita o acesso ao GPS para enviar sua posição real."
            return
        }
        if (!LocationHelper.isLocationEnabled(appContext)) {
            _gpsStatus.value = GpsStatus.GPS_DISABLED
            _feedbackMessage.value = "Ative o GPS do aparelho para enviar seu pedido com sua posição real."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val loc = LocationHelper.getRealLocation(appContext) ?: _currentGps.value
            if (loc == null) {
                _isBusy.value = false
                _gpsStatus.value = GpsStatus.UNAVAILABLE
                _feedbackMessage.value = "Não foi possível obter sua posição GPS ainda. Aguarde um instante e tente novamente."
                return@launch
            }
            _currentGps.value = loc
            _gpsStatus.value = GpsStatus.ACTIVE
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
            _feedbackMessage.value = if (synced) {
                "Pedido de ${categoria.label} enviado com sua posição GPS real e sincronizado na nuvem!"
            } else {
                "Pedido de ${categoria.label} registrado na sua posição GPS real! Cooldown de 15 min ativado."
            }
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
            val loc = LocationHelper.getRealLocation(appContext) ?: _currentGps.value
            val lat = loc?.lat ?: 0.0
            val lng = loc?.lng ?: 0.0
            repository.registrarAbordagem(
                municipioId = prefsState.value.municipioId,
                ambulanteId = ambulanteId,
                tokenQr = tokenQr,
                status = status,
                observacao = observacao,
                lat = lat,
                lng = lng,
                fiscalUid = _currentUser.value?.uid
            )
            SyncLogsWorker.enqueue(appContext)
            _isBusy.value = false
            val gpsNote = if (loc != null) "com GPS real" else "sem sinal GPS no momento"
            _feedbackMessage.value = "Abordagem ($status) salva $gpsNote e enfileirada para sincronização."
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
                onFailure = { it.localizedMessage ?: "Modo offline: usando base local do Room." }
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
