package com.rajiya.ai.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.premierGlow
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun LicenseLockScreen(
    isChecking: Boolean,
    errorMessage: String,
    onActivateLicense: (String) -> Unit
) {
    val context = LocalContext.current
    var licenseInput by remember { mutableStateOf("") }

    JarvisBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF3A1219).copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.7f))
            ) {
                Text(
                    text = "TRIAL EXPIRED • LICENSE REQUIRED",
                    color = Color(0xFFFF8A8A),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(26.dp))

            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ArcCyan.copy(alpha = 0.28f), HudSurface.copy(alpha = 0.9f))
                        )
                    )
                    .border(2.dp, ArcCyan.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Locked",
                    tint = ArcCyan,
                    modifier = Modifier.size(42.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "SK SAGOR AI",
                color = ArcCyan,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "আপনার ২০ মিনিটের ফ্রি ট্রায়াল শেষ হয়েছে।\nচালিয়ে যেতে বৈধ License Key দিন।",
                color = InkSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = licenseInput,
                onValueChange = { licenseInput = it },
                placeholder = {
                    Text("SAGOR-XXXX-XXXX", color = InkSecondary.copy(alpha = 0.6f))
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArcCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    cursorColor = ArcCyan,
                    focusedContainerColor = HudSurface.copy(alpha = 0.85f),
                    unfocusedContainerColor = HudSurface.copy(alpha = 0.75f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF8080),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { onActivateLicense(licenseInput) },
                enabled = !isChecking && licenseInput.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = VoidBlack,
                    disabledContainerColor = ReactorBlue.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .premierGlow(ArcCyan, cornerRadius = 50.dp, enabled = !isChecking && licenseInput.isNotBlank())
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = VoidBlack,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("VERIFYING...", fontWeight = FontWeight.Bold)
                } else {
                    Text("ACTIVATE LICENSE", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                }
            }

            Spacer(Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = HudSurface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "লাইসেন্স কী নিতে যোগাযোগ করুন (SK SAGOR):",
                        color = InkSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://wa.me/8801608872287")
                                )
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).premierGlow(ArcCyan, cornerRadius = 50.dp).premierGlow(EmeraldReady, cornerRadius = 50.dp)
                        ) {
                            Text("WhatsApp", color = EmeraldReady, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://t.me/SK_SAGOR_16")
                                )
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Telegram", color = ArcCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
