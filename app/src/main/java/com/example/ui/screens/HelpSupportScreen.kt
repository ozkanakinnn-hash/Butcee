package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.EditorialCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily

private data class FaqTopic(
    val title: String,
    val body: String
)

private val davetimFaqTopics = listOf(
    FaqTopic(
        title = "QR kod ve fotoğraf yükleme sınırları nelerdir?",
        body = "Misafirler ve organizatörler tek seferde en fazla 10 adet JPG, PNG, WEBP veya MP4 dosyası seçebilir (dosya başına maksimum 100 MB). Aynı fotoğrafın tekrar yüklenmesi SHA-256 doğrulaması ile otomatik engellenir. Albüm erişimini dilediğiniz an QR & Paylaş ekranından kapatabilirsiniz."
    ),
    FaqTopic(
        title = "Paylaşılan davet linki tarayıcıda nasıl açılır?",
        body = "DAVETİM şu anda Android uygulaması olarak çalışmaktadır; uygulama içinde oluşturulan davetiye linki ve kişi özel QR kodu paylaşılabilir formatta üretilir. Misafirlerin tarayıcı üzerinden kurulumsuz LCV veya fotoğraf yükleyebilmesi için ayrı bir web alanı / Cloud Storage barındırması gerekir."
    ),
    FaqTopic(
        title = "Toplu misafir listesi ve CSV içe/dışa aktarma nasıl çalışır?",
        body = "Misafir Listem ekranındaki 'Toplu Ekle / CSV' butonundan satır satır isim yapıştırabilir veya .csv/.txt dosyası seçebilirsiniz. 'Ad Soyad;Kişi;Grup;Masa;Telefon' formatı desteklenir ve aynı isimdeki mükerrer kayıtlar otomatik atlanır."
    ),
    FaqTopic(
        title = "Yapay Zekâ fotoğraf analizi ve KVKK gizliliği",
        body = "AI fotoğraf analizi yalnızca açık KVKK onayınız verildiğinde çalışır ve kesinlikle yüz tanıma veya biyometrik kimlik tespiti yapmaz. Profil ekranından veri saklama süresini belirleyebilir veya tüm organizasyon verilerinizi kalıcı olarak silebilirsiniz."
    ),
    FaqTopic(
        title = "Yaklaşan etkinlik bildirimleri gelmiyorsa ne yapmalıyım?",
        body = "Sağ üstteki Ayarlar çarkından 'Bildirim İznini Onayla' butonuna dokunun ve otomatik hatırlatıcıyı etkinleştirin. Android pil optimizasyonu açık cihazlarda Sistem Bildirim Ayarları üzerinden bildirim kanallarına izin verdiğinizden emin olun."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extras = DavetimThemeExtras.colors
    var expandedIndices by remember { mutableStateOf(setOf(0)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Yardım ve Destek",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                EditorialCard(
                    containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.25f else 0.36f),
                    borderColor = extras.blushAccent,
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "her zaman yanınızdayız",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GreatVibesFamily,
                                fontSize = 21.sp
                            ),
                            color = extras.coralDeep
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = extras.coralAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DAVETİM Destek Merkezi",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Davetiye tasarımı, misafir listesi, masa planı, QR anı albümü ve gizlilik ayarlarıyla ilgili sık sorulan soruları aşağıda bulabilirsiniz.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            itemsIndexed(davetimFaqTopics) { index, topic ->
                val isExpanded = index in expandedIndices
                EditorialCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedIndices = if (isExpanded) expandedIndices - index else expandedIndices + index
                        }
                        .testTag("faq_item_$index")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = topic.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "Daralt" else "Genişlet",
                                tint = extras.coralAccent
                            )
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Text(
                                text = topic.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                EditorialCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "İletişim & Geri Bildirim",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Teknik destek veya organizasyon talepleriniz için doğrudan e-posta gönderebilirsiniz: destek@davetim.app",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:destek@davetim.app")
                                        putExtra(Intent.EXTRA_SUBJECT, "DAVETİM Destek Talebi")
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { onShowMessage("Cihazınızda e-posta uygulaması bulunamadı.") }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("support_email_button")
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("E-posta Gönder")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString("destek@davetim.app"))
                                    onShowMessage("destek@davetim.app panoya kopyalandı.")
                                },
                                border = BorderStroke(1.dp, extras.cardBorder),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kopyala", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}
