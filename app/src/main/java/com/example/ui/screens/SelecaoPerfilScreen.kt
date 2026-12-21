package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.model.PerfilUsuario
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaInkMuted
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaNavyContainer
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSun
import com.example.ui.theme.OrlaSunBright
import com.example.ui.theme.OrlaSunContainer
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.OrlaTeal
import com.example.ui.theme.OrlaTealContainer
import com.example.ui.theme.StatusRegularGreen
import com.google.firebase.auth.FirebaseUser

@Composable
fun SelecaoPerfilScreen(
    currentUser: FirebaseUser?,
    ambulantesCount: Int,
    pingsCount: Int,
    logsCount: Int,
    isBusy: Boolean,
    contentPadding: PaddingValues,
    onSelectPerfil: (PerfilUsuario) -> Unit,
    onVoltarVeranista: () -> Unit,
    onPopularDemo: () -> Unit,
    onAuthFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isSigningIn by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(contentPadding)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Back to Veranista row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                TextButton(
                    onClick = onVoltarVeranista,
                    colors = ButtonDefaults.textButtonColors(contentColor = OrlaNavy),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("voltar_veranista_button")
                ) {
                    Text("← Voltar para Veranista", fontWeight = FontWeight.Bold)
                }
            }

            // Coastal Hero Banner with crisp scrim
            Surface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 4.dp,
                color = OrlaNavy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.height(168.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.hero_orla_beach_1797810768307),
                        contentDescription = "Orla ensolarada de Matinhos/PR",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x33032636),
                                        Color(0xCC032636),
                                        Color(0xF2032636)
                                    )
                                )
                            )
                    )
                    // Top city chip
                    Surface(
                        color = OrlaSurfaceWhite.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = OrlaNavy,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Matinhos / PR",
                                style = MaterialTheme.typography.labelSmall,
                                color = OrlaNavy,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "Acesso Equipe",
                            style = MaterialTheme.typography.displayLarge,
                            color = OrlaSurfaceWhite
                        )
                        Text(
                            text = "Entre com sua conta e escolha Ambulante ou Fiscal Municipal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE3F2F8)
                        )
                    }
                }
            }

            // Google Sign-In Status Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OrlaSurfaceWhite,
                border = BorderStroke(1.5.dp, if (currentUser != null) StatusRegularGreen else OrlaNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (currentUser != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (currentUser != null) StatusRegularGreen else OrlaNavy,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = if (currentUser != null) "Conectado com Google" else "Login Google (Nuvem)",
                                style = MaterialTheme.typography.labelLarge,
                                color = OrlaInk
                            )
                            Text(
                                text = currentUser?.email ?: "Opcional no modo offline-first (Room)",
                                style = MaterialTheme.typography.labelSmall,
                                color = OrlaInkMuted
                            )
                        }
                    }
                    if (currentUser != null) {
                        IconButton(
                            onClick = {
                                signOutGoogle(credentialManager, scope) {
                                    onAuthFeedback("Sessão Google encerrada. Dados locais mantidos no Room.")
                                }
                            },
                            modifier = Modifier.testTag("google_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Logout,
                                contentDescription = "Sair da conta Google",
                                tint = OrlaNavy
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthFeedback("Conectado com Google! Firestore pronto para sincronização.")
                                    },
                                    onAuthError = { err ->
                                        isSigningIn = false
                                        onAuthFeedback(err)
                                    },
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    }
                                )
                            },
                            enabled = !isSigningIn,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Entrar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Section Title
            Text(
                text = "Escolha sua opção de acesso",
                style = MaterialTheme.typography.titleLarge,
                color = OrlaInk,
                modifier = Modifier.padding(top = 4.dp)
            )

            PerfilRoleCard(
                title = "Ambulante Regularizado",
                subtitle = "Mapa de calor OpenStreetMap (20 min, ~80m) e Carteirinha Digital com QR Code.",
                badge = "Demanda em tempo real",
                icon = Icons.Filled.Storefront,
                accentColor = OrlaTeal,
                containerColor = OrlaTealContainer,
                testTag = "perfil_ambulante_button",
                onClick = { onSelectPerfil(PerfilUsuario.AMBULANTE) }
            )

            PerfilRoleCard(
                title = "Fiscal Municipal",
                subtitle = "Validação offline em ms (Tela Verde/Vermelha) com CameraX, ML Kit e GPS.",
                badge = "Offline-First • Room",
                icon = Icons.Filled.Shield,
                accentColor = OrlaNavy,
                containerColor = OrlaNavyContainer,
                testTag = "perfil_fiscal_button",
                onClick = { onSelectPerfil(PerfilUsuario.FISCAL) }
            )

            // Compact local cache summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill("Ambulantes", ambulantesCount.toString(), Modifier.weight(1f))
                StatPill("Pings 20m", pingsCount.toString(), Modifier.weight(1f))
                StatPill("Abordagens", logsCount.toString(), Modifier.weight(1f))
            }

            // Discreet "Popular Dados Demo" button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onPopularDemo,
                        enabled = !isBusy,
                        colors = ButtonDefaults.textButtonColors(contentColor = OrlaNavy),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("popular_demo_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Dataset,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Popular Dados Demo (Matinhos/PR)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PerfilRoleCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = OrlaSurfaceWhite,
        border = BorderStroke(2.dp, accentColor.copy(alpha = 0.85f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(30.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = containerColor
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = OrlaInk
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OrlaInkMuted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Abrir $title",
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = OrlaSurfaceWhite,
        border = BorderStroke(1.dp, OrlaOutline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = OrlaNavy
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OrlaInkMuted
            )
        }
    }
}
