package com.example.reminder

import java.util.Calendar

/**
 * Günde bir gönderilen manevi hatırlatma. Suçlamayan, kısa sorular; ayet/hadis alıntısı içermez
 * (kaynaksız söz eklememek için). Her gün sıradaki mesaj gelir, art arda aynı mesaj çıkmaz.
 */
object DailyReminderMessages {
  private val messages = listOf(
    ("Bugün ahiretin için ne yaptın?" to "Bir dua, bir sayfa Kur'an, küçük bir iyilik… Gün bitmeden hâlâ vaktin var.") to
      ("What did you do for your hereafter today?" to "A prayer, a page of Quran, a small kindness… there is still time today."),
    ("Bugünü bir dua ile kapat" to "Sevdiklerin için bir dakikanı ayır; adlarını anarak dua et.") to
      ("End today with a dua" to "Take a minute for the people you love and mention them by name."),
    ("Kur'an'a bugün dokundun mu?" to "Bir sayfa birkaç dakika sürer. Kaldığın yerden devam et.") to
      ("Did you open the Quran today?" to "One page takes a few minutes. Continue where you left off."),
    ("Bugün kimin gönlünü aldın?" to "Bir mesaj, bir telefon, bir teşekkür… Kırdığın biri varsa barışmak için güzel bir akşam.") to
      ("Whose heart did you lift today?" to "A message, a call, a thank-you… a good evening to make peace with someone."),
    ("Bugünün namazları nasıl geçti?" to "Kıldıklarını işaretle; kaçırdıkların kaza listende unutulmasın.") to
      ("How were your prayers today?" to "Mark the ones you prayed so missed ones are not forgotten."),
    ("Bugün neye şükrettin?" to "Üç nimet say ve şükret. Gününün nasıl değiştiğini fark edeceksin.") to
      ("What are you grateful for today?" to "Name three blessings and give thanks. Notice how your day changes."),
    ("Küçük bir sadaka, büyük bir niyet" to "Bir tebessüm, bir yardım, bir lokma… Bugün birine iyilik yapabildin mi?") to
      ("A small charity, a big intention" to "A smile, a helping hand, a meal… were you able to do good for someone today?"),
    ("Bir dakikan zikre" to "33 Sübhanallah, 33 Elhamdülillah, 33 Allahuekber. Zikirmatik hazır.") to
      ("One minute of dhikr" to "33 Subhanallah, 33 Alhamdulillah, 33 Allahu Akbar. Your counter is ready."),
    ("Kendinle kısa bir muhasebe" to "Bugün iyi ki yaptım dediğin ne vardı? Yarın neyi daha güzel yapmak istersin?") to
      ("A short look at your day" to "What are you glad you did today? What would you like to do better tomorrow?"),
    ("Tövbe kapısı açık" to "Bugün bir hata yaptıysan umutsuz olma; içten bir tövbeyle güne temiz bir son ver.") to
      ("The door of repentance is open" to "If you made a mistake today, do not lose hope; end the day with sincere repentance."),
    ("Vefat etmiş sevdiklerin için" to "Onlara bugün bir Fatiha gönderdin mi?") to
      ("For the loved ones you have lost" to "Did you recite a Fatiha for them today?"),
    ("Yarının niyetini bugünden et" to "Yarın yapmak istediğin tek bir iyiliği belirle; niyet etmek güzel bir başlangıçtır.") to
      ("Set tomorrow's intention tonight" to "Choose one good deed for tomorrow; intending it is a beautiful start."),
  )

  fun forDay(english: Boolean, day: Calendar): Pair<String, String> {
    val index = ((day.timeInMillis + day.timeZone.getOffset(day.timeInMillis)) / 86_400_000L % messages.size).toInt()
    return messages[index].let { if (english) it.second else it.first }
  }

  val size get() = messages.size
}
