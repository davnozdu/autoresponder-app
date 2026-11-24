package com.davnozdu.autoresponder.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.davnozdu.autoresponder.data.EventLog
import com.davnozdu.autoresponder.data.Settings
import com.davnozdu.autoresponder.rules.SimUtil
import com.davnozdu.autoresponder.llm.LlmConfig
import com.davnozdu.autoresponder.llm.LlmFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppTheme { AppScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val s = remember { Settings(ctx) }
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(s.enabled) }
    var respCalls by remember { mutableStateOf(s.respondCalls) }
    var priceSrc by remember { mutableStateOf(com.davnozdu.autoresponder.store.Prices.source(ctx)) }
    var priceCount by remember { mutableStateOf(com.davnozdu.autoresponder.store.Prices.rows(ctx).size) }
    var smsCmdOn by remember { mutableStateOf(s.smsCommandsOn) }
    var smsCmdNums by remember { mutableStateOf(s.smsCommandNumbers) }
    var newCmdNum by remember { mutableStateOf("") }
    var digestOn by remember { mutableStateOf(s.digestEnabled) }
    var quietOn by remember { mutableStateOf(s.quietHoursOn) }
    var quietStart by remember { mutableStateOf(s.quietStartMin) }
    var quietEnd by remember { mutableStateOf(s.quietEndMin) }
    var respSms by remember { mutableStateOf(s.respondSms) }
    var notifOn by remember { mutableStateOf(s.notificationsEnabled) }
    var blnMode by remember { mutableStateOf(s.blNotifMode) }
    var blnDelay by remember { mutableStateOf(s.blNotifDelayMin.toString()) }
    var blnDaily by remember { mutableStateOf(s.blDailyTimeMin) }
    var trigDnd by remember { mutableStateOf(s.triggerOnDnd) }
    var trigSched by remember { mutableStateOf(s.triggerOnSchedule) }
    var sim1On by remember { mutableStateOf(s.sim1Enabled) }
    var sim2On by remember { mutableStateOf(s.sim2Enabled) }
    var prefixes1 by remember { mutableStateOf(s.prefixesRaw(0).joinToString(",")) }
    var prefixes2 by remember { mutableStateOf(s.prefixesRaw(1).joinToString(",")) }
    var schedMode by remember { mutableStateOf(s.scheduleMode) }
    var workStart by remember { mutableStateOf(s.workStartMin) }
    var workEnd by remember { mutableStateOf(s.workEndMin) }
    var workDays by remember { mutableStateOf(s.workDaysMask) }
    var llmCap by remember { mutableStateOf(s.llmDailyCap.toString()) }
    var startMin by remember { mutableStateOf(s.scheduleStartMin) }
    var endMin by remember { mutableStateOf(s.scheduleEndMin) }
    var exStarred by remember { mutableStateOf(s.excludeStarred) }
    var exContacts by remember { mutableStateOf(s.excludeContacts) }
    var respectDnd by remember { mutableStateOf(s.respectDndPriority) }
    var headsetForceAnswer by remember { mutableStateOf(s.headsetForceAnswer) }
    var promptCall by remember { mutableStateOf(s.promptCall) }
    var promptSms by remember { mutableStateOf(s.promptSms) }
    var aiPrefix by remember { mutableStateOf(s.aiPrefix) }
    var bizInfo by remember { mutableStateOf(s.businessInfo) }
    var maxReplies by remember { mutableStateOf(s.maxReplies.toString()) }
    var timeoutH by remember { mutableStateOf(s.timeoutHours.toString()) }
    var maxSeg by remember { mutableStateOf(s.maxSegments.toString()) }
    var replyDelay by remember { mutableStateOf(s.replyDelayMs.toString()) }
    var batchWait by remember { mutableStateOf((s.batchWaitMs / 1000).toString()) }
    var notifAge by remember { mutableStateOf(s.notifMaxAgeMin.toString()) }
    var smsSlot by remember { mutableStateOf(s.smsSlot) }
    var warnOn by remember { mutableStateOf(s.warnEnabled) }
    var favorites by remember { mutableStateOf(s.favorites) }
    var newFav by remember { mutableStateOf("") }
    var crmOn by remember { mutableStateOf(s.crmEnabled) }
    var crmUrl by remember { mutableStateOf(s.crmBaseUrl) }
    var crmToken by remember { mutableStateOf(s.crmToken) }
    var crmAlways by remember { mutableStateOf(s.crmAlwaysAnswer) }
    var crmStatus by remember { mutableStateOf("") }
    var aboutSrc by remember { mutableStateOf(com.davnozdu.autoresponder.store.AboutInfo.source(ctx)) }
    var holOn by remember { mutableStateOf(s.holidaysEnabled) }
    var holSrc by remember { mutableStateOf(com.davnozdu.autoresponder.store.Holidays.source(ctx)) }
    var backupOn by remember { mutableStateOf(s.backupEnabled) }
    var backupKeep by remember { mutableStateOf(s.backupKeep.toString()) }
    var backupHour by remember { mutableStateOf(s.backupHour.toString()) }
    var backups by remember { mutableStateOf(com.davnozdu.autoresponder.store.Backup.list()) }
    val sims = remember { SimUtil.activeSims(ctx) }
    var defLang by remember { mutableStateOf(s.defaultLang) }

    var warnRu by remember { mutableStateOf(s.warnTemplateRaw("ru")) }
    var warnCs by remember { mutableStateOf(s.warnTemplateRaw("cs")) }
    var warnEn by remember { mutableStateOf(s.warnTemplateRaw("en")) }
    var tplRu by remember { mutableStateOf(s.template("ru")) }
    var tplCs by remember { mutableStateOf(s.template("cs")) }
    var tplEn by remember { mutableStateOf(s.template("en")) }

    var llmOn by remember { mutableStateOf(s.llmEnabled) }
    var llmMode by remember { mutableStateOf(s.llmMode) }
    var localGpu by remember { mutableStateOf(s.llmLocalGpu) }
    var localReady by remember { mutableStateOf(com.davnozdu.autoresponder.llm.LocalTextModel.isReady(ctx)) }
    var localDownloading by remember { mutableStateOf(false) }
    var localProgress by remember { mutableStateOf(0L) }
    var localStatus by remember { mutableStateOf("") }
    var llmThink by remember { mutableStateOf(s.llmThink) }
    var provider by remember { mutableStateOf(s.llmProvider) }
    var baseUrl by remember { mutableStateOf(s.llmBaseUrl) }
    var apiKey by remember { mutableStateOf(s.llmApiKey) }
    var model by remember { mutableStateOf(s.llmModel) }
    var models by remember { mutableStateOf(listOf<String>()) }
    var status by remember { mutableStateOf("") }
    var exportKeys by remember { mutableStateOf(s.exportSecrets) }
    var updStatus by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<com.davnozdu.autoresponder.update.UpdateInfo?>(null) }
    var updBusy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (System.currentTimeMillis() - s.lastUpdateCheck > 86_400_000L) {
            val res = withContext(Dispatchers.IO) { com.davnozdu.autoresponder.update.Updater.check() }
            s.lastUpdateCheck = System.currentTimeMillis()
            if (res is com.davnozdu.autoresponder.update.UpdateCheck.Available) update = res.info
            updStatus = updLabel(res)
        }
    }
    // Поиск по настройкам: sectionOpen/requesters общие на весь экран (не внутри каждой
    // ExpandableSection по отдельности) — иначе прыжок из поиска не мог бы раскрыть и
    // прокрутить секцию, ничего не зная о её внутреннем состоянии. Прокидываются вниз через
    // CompositionLocal (LocalSectionOpen и т.п. у ExpandableSection), а не параметрами — иначе
    // пришлось бы править сигнатуру всех ~27 существующих вызовов ExpandableSection.
    var searchQuery by remember { mutableStateOf("") }
    val sectionOpen = remember { mutableStateMapOf<String, Boolean>() }
    val sectionRequesters = remember { mutableMapOf<String, BringIntoViewRequester>() }
    var highlightedSection by remember { mutableStateOf<String?>(null) }
    fun jumpToSetting(section: String) {
        searchQuery = ""
        sectionOpen[section] = true
        highlightedSection = section
        scope.launch {
            delay(120) // дать Compose переразметить только что раскрывшуюся секцию
            sectionRequesters[section]?.bringIntoView()
            delay(1200)
            if (highlightedSection == section) highlightedSection = null
        }
    }

    var llm2On by remember { mutableStateOf(s.llm2Enabled) }
    var provider2 by remember { mutableStateOf(s.llm2Provider) }
    var baseUrl2 by remember { mutableStateOf(s.llm2BaseUrl) }
    var apiKey2 by remember { mutableStateOf(s.llm2ApiKey) }
    var model2 by remember { mutableStateOf(s.llm2Model) }
    var models2 by remember { mutableStateOf(listOf<String>()) }
    var status2 by remember { mutableStateOf("") }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}
    // Импорт избранных (звёздных) контактов в общий список.
    // Мессенджер показывает в уведомлении имя из телефонной книги — импортируем именно имена.
    fun importStarredContacts() {
        val names = com.davnozdu.autoresponder.rules.ContactUtil.starredNames(ctx)
        val added = s.addFavorites(names)
        favorites = s.favorites
        Toast.makeText(ctx, when {
            names.isEmpty() -> "В телефонной книге нет избранных (звёздных) контактов"
            added == 0 -> "Все ${names.size} избранных уже в списке"
            else -> "Добавлено $added из ${names.size} избранных контактов"
        }, Toast.LENGTH_LONG).show()
    }
    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) importStarredContacts()
        else Toast.makeText(ctx, "Без доступа к контактам импорт невозможен", Toast.LENGTH_SHORT).show()
    }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}
    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(s.exportJson(exportKeys).toByteArray()) }
                Toast.makeText(ctx, "Настройки сохранены", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "Ошибка сохранения", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val txt = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
                if (s.importJson(txt)) {
                    Toast.makeText(ctx, "Настройки загружены", Toast.LENGTH_SHORT).show()
                    (ctx as? Activity)?.recreate()
                } else Toast.makeText(ctx, "Неверный файл", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "Ошибка загрузки", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val mdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val txt = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
                com.davnozdu.autoresponder.store.AboutInfo.saveAppCopy(ctx, txt)
                aboutSrc = com.davnozdu.autoresponder.store.AboutInfo.source(ctx)
                Toast.makeText(ctx, "Файл «О компании» загружен", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(ctx, "Ошибка загрузки .md", Toast.LENGTH_SHORT).show() }
        }
    }
    val holLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val txt = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
                com.davnozdu.autoresponder.store.Holidays.saveAppCopy(ctx, txt)
                holSrc = com.davnozdu.autoresponder.store.Holidays.source(ctx)
                Toast.makeText(ctx, "Список праздников загружен", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(ctx, "Ошибка загрузки списка", Toast.LENGTH_SHORT).show() }
        }
    }
    val priceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val txt = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
                com.davnozdu.autoresponder.store.Prices.saveAppCopy(ctx, txt)
                priceSrc = com.davnozdu.autoresponder.store.Prices.source(ctx)
                priceCount = com.davnozdu.autoresponder.store.Prices.rows(ctx).size
                Toast.makeText(ctx, "Прайс загружен: $priceCount строк", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(ctx, "Ошибка загрузки прайса", Toast.LENGTH_SHORT).show() }
        }
    }
    val contactLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) {
            ctx.contentResolver.query(uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use {
                if (it.moveToFirst()) {
                    s.addFavorite(it.getString(0)); favorites = s.favorites
                }
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("AutoResponder", style = MaterialTheme.typography.titleLarge)
                        Text("автоматические ответы", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    Icon(Icons.Outlined.SmartToy, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Первым элементом, а не за иконкой в TopAppBar — экран и так один длинный скролл,
            // поле сразу видно без лишнего тапа/раскрытия, а результаты просто раздвигают
            // контент ниже как обычная карточка, без абсолютного позиционирования поверх экрана.
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Искать настройку…") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Очистить")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (searchQuery.isNotBlank()) {
                        // По вхождению подстроки в ЗАГОЛОВОК пункта (см. settingsSearchIndex),
                        // без учёта регистра — не по разделам содержимого: пункт может лежать в
                        // секции, чьё название вообще не содержит искомое слово (пример — сам
                        // пользователь: «Чёрный список» находится в секции «Списки и приложения»).
                        val foldedQuery = searchFold(searchQuery)
                        val results = settingsSearchIndex.filter { searchFold(it.label).contains(foldedQuery) }
                        if (results.isEmpty()) {
                            Text("Ничего не найдено", style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp))
                        } else {
                            Column(Modifier.padding(top = 4.dp)) {
                                results.forEach { r ->
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clickable { jumpToSetting(r.section) }
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(r.label, style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f))
                                        Text(r.section, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CompositionLocalProvider(
                LocalSectionOpen provides sectionOpen,
                LocalSectionRequesters provides sectionRequesters,
                LocalHighlightedSection provides highlightedSection
            ) {
            update?.let { u ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Доступно обновление: ${u.version}", style = MaterialTheme.typography.titleMedium)
                        if (u.notes.isNotBlank()) Text(u.notes, style = MaterialTheme.typography.bodySmall)
                        Button(enabled = !updBusy, onClick = {
                            updBusy = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    val f = com.davnozdu.autoresponder.update.Updater.download(ctx, u.apkUrl)
                                    f != null && com.davnozdu.autoresponder.update.Updater.install(ctx, f)
                                }
                                updBusy = false
                                Toast.makeText(ctx, if (ok) "Устанавливаю…" else "Ошибка обновления", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(if (updBusy) "Загрузка…" else "Обновить") }
                    }
                }
            }

            StatusOverviewCard(
                enabled = enabled,
                calls = respCalls,
                sms = respSms,
                notifications = notifOn,
                onStatus = { ctx.startActivity(Intent(ctx, StatusActivity::class.java)) },
                onInbox = { ctx.startActivity(Intent(ctx, InboxActivity::class.java)) },
                onHistory = { ctx.startActivity(Intent(ctx, HistoryActivity::class.java)) }
            )

            ExpandableSection("Голосовой автоответчик") {
                val amDb = com.davnozdu.autoresponder.store.HistoryDb.get(ctx)
                var amNew by remember { mutableStateOf(0) }
                // LaunchedEffect(Unit) считал бы только один раз, при первом входе в композицию
                // — вернувшись из AmRecordingsActivity (прослушал/отметил всё), счётчик тут
                // оставался бы старым: MainActivity не пересоздаётся, просто ставится на паузу
                // и возобновляется. Пересчитываем на каждый ON_RESUME — ровно момент, когда
                // могли вернуться с экрана записей. Живой баг: «0 новых» в базе, а кнопка
                // всё равно показывала старое число.
                val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            scope.launch { amNew = withContext(Dispatchers.IO) { amDb.amRecNewCount() } }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(obs)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
                }
                Button(onClick = { ctx.startActivity(Intent(ctx, AmRecordingsActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Записи автоответчика" + if (amNew > 0) " · $amNew новых" else "")
                }

                Spacer(Modifier.height(8.dp))
                Text("Входящий звонок в закрытом режиме (DND/нерабочее время):",
                    style = MaterialTheme.typography.labelMedium)
                var useAmForClosed by remember { mutableStateOf(s.callClosedMode == 1) }
                SwitchRow(
                    if (useAmForClosed) "Использовать автоответчик: ДА" else "Использовать автоответчик: НЕТ (ответ SMS)",
                    useAmForClosed
                ) { useAmForClosed = it; s.callClosedMode = if (it) 1 else 0 }
                Text("Чёрный список всегда идёт на голосовой автоответчик, независимо от этого.",
                    style = MaterialTheme.typography.bodySmall)

                Spacer(Modifier.height(8.dp))
                Text("Приветствие:", style = MaterialTheme.typography.labelMedium)
                Text("Оно же звучит после кнопки «Автоответчик» на карточке скрининга " +
                    "и после таймаута скрининга.", style = MaterialTheme.typography.bodySmall)
                var greetSrc by remember { mutableStateOf(s.amGreetingSource) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(greetSrc == 0, { greetSrc = 0; s.amGreetingSource = 0 }, { Text("Синтез (TTS)") })
                    FilterChip(greetSrc == 1, { greetSrc = 1; s.amGreetingSource = 1 }, { Text("Свой файл") })
                }
                if (greetSrc == 0) {
                    var gText by remember { mutableStateOf(s.amGreetingText) }
                    OutlinedTextField(gText, { gText = it; s.amGreetingText = it },
                        label = { Text("Текст приветствия") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("Язык голоса TTS (важно указать явно — иначе движок может молча " +
                        "озвучить не тем голосом, если языка устройства у него нет):",
                        style = MaterialTheme.typography.bodySmall)
                    var gLang by remember { mutableStateOf(s.amGreetingLang) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LangChip("Авто", "", gLang) { gLang = it; s.amGreetingLang = it }
                        LangChip("CS", "cs", gLang) { gLang = it; s.amGreetingLang = it }
                        LangChip("RU", "ru", gLang) { gLang = it; s.amGreetingLang = it }
                        LangChip("EN", "en", gLang) { gLang = it; s.amGreetingLang = it }
                        LangChip("UK", "uk", gLang) { gLang = it; s.amGreetingLang = it }
                    }
                } else {
                    var gFile by remember { mutableStateOf(s.amGreetingFile) }
                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) scope.launch {
                            val p = withContext(Dispatchers.IO) { importGreetingFile(ctx, uri) }
                            if (p != null) {
                                s.amGreetingFile = p; gFile = p
                                Toast.makeText(ctx, "Файл приветствия сохранён", Toast.LENGTH_SHORT).show()
                            } else Toast.makeText(ctx, "Не удалось прочитать файл", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Button(onClick = { picker.launch("audio/*") }) { Text("Выбрать аудиофайл") }
                    Text(if (gFile.isNotBlank()) "Файл: ${java.io.File(gFile).name}" else "Файл не выбран",
                        style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(8.dp))
                var msgSec by remember { mutableStateOf(s.amMaxMessageSec.toString()) }
                OutlinedTextField(msgSec, { msgSec = it; it.toIntOrNull()?.let { v -> s.amMaxMessageSec = v } },
                    label = { Text("Секунд на сообщение клиента") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth())

                var silent by remember { mutableStateOf(s.amSilentToOwner) }
                var vibrate by remember { mutableStateOf(s.amVibrateToOwner) }
                var vibrationInterval by remember { mutableStateOf(s.amVibrationIntervalSec) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(vibrate, { vibrate = it; s.amVibrateToOwner = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Вибрация при автоответе (кроме DND)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Интервал вибрации: $vibrationInterval сек.", modifier = Modifier.weight(1f))
                    TextButton(enabled = vibrate && vibrationInterval > 1, onClick = {
                        vibrationInterval--; s.amVibrationIntervalSec = vibrationInterval
                    }) { Text("−") }
                    TextButton(enabled = vibrate && vibrationInterval < 60, onClick = {
                        vibrationInterval++; s.amVibrationIntervalSec = vibrationInterval
                    }) { Text("+") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(silent, { silent = it; s.amSilentToOwner = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Тихий режим: не слышу звонок и абонента, запись идёт")
                }
            }

            ExpandableSection("Дешифровка записей (речь → текст)") {
                Text("Кнопка рядом с ▶ на экране записей автоответчика прогоняет аудио через "
                    + "распознавание речи и показывает текст под записью. Язык клиента "
                    + "определяется автоматически (не привязан к языку приветствия).",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                var trProvider by remember { mutableStateOf(s.transcribeProvider) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(trProvider == "groq",
                        {
                            trProvider = "groq"; s.transcribeProvider = "groq"
                            // Ушли с локального провайдера — recognizer (сотни МБ в памяти)
                            // больше не нужен прямо сейчас, отпускаем сразу, не дожидаясь
                            // таймера простоя в LocalTranscriber.
                            com.davnozdu.autoresponder.llm.LocalTranscriber.release()
                        }, { Text("Groq (облако)") })
                    FilterChip(trProvider == "local",
                        { trProvider = "local"; s.transcribeProvider = "local" }, { Text("Локально (Parakeet)") })
                    FilterChip(trProvider == "gemma4", {
                        trProvider = "gemma4"; s.transcribeProvider = "gemma4"
                        com.davnozdu.autoresponder.llm.LocalTranscriber.release()
                    }, { Text("Локально (Gemma 4)") })
                }
                Spacer(Modifier.height(8.dp))
                if (trProvider == "groq") {
                    var trKey by remember { mutableStateOf(s.transcribeApiKey) }
                    OutlinedTextField(trKey, { trKey = it; s.transcribeApiKey = it },
                        label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    var trModel by remember { mutableStateOf(s.transcribeModel) }
                    OutlinedTextField(trModel, { trModel = it; s.transcribeModel = it },
                        label = { Text("Модель") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("По умолчанию whisper-large-v3-turbo") })
                } else if (trProvider == "gemma4") {
                    Text("Gemma 4 E2B использует ту же модель, что текстовый офлайн-режим. " +
                        "Записи длиннее 30 секунд обрабатываются частями. " +
                        "Для быстрой обычной расшифровки рекомендуется Parakeet.",
                        style = MaterialTheme.typography.bodySmall)
                    Text(if (com.davnozdu.autoresponder.llm.LocalTextModel.isReady(ctx))
                        "Модель установлена" else "Скачайте модель в разделе «LLM — основная модель»",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    val lt = com.davnozdu.autoresponder.llm.LocalTranscriber
                    var modelReady by remember { mutableStateOf(lt.isModelReady(ctx)) }
                    var modelSizeMb by remember { mutableStateOf(lt.modelSizeMb(ctx)) }
                    var downloading by remember { mutableStateOf(false) }
                    var progressText by remember { mutableStateOf("") }
                    var downloadError by remember { mutableStateOf<String?>(null) }
                    Text("NVIDIA Parakeet-TDT-0.6B (~670МБ, скачивается один раз) — дальше "
                        + "работает без интернета. Понимает ru/cs/en и ещё ~22 языка, язык "
                        + "определяется сам, как и у облачного варианта.",
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    when {
                        modelReady -> {
                            Text("Модель скачана (${modelSizeMb}МБ)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary)
                            OutlinedButton(onClick = {
                                lt.deleteModel(ctx); modelReady = false; modelSizeMb = 0
                            }) { Text("Удалить модель") }
                        }
                        downloading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(progressText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        else -> {
                            Button(onClick = {
                                downloading = true; downloadError = null
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            lt.downloadModel(ctx) { name, doneMb, totalMb ->
                                                // Колбэк дёргается из IO-потока (внутри уже
                                                // идущего withContext) — на главный поток для
                                                // безопасной мутации Compose-состояния.
                                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                    progressText = if (totalMb > 0) "$name: $doneMb / $totalMb МБ"
                                                                   else "$name: $doneMb МБ"
                                                }
                                            }
                                        }
                                    }
                                    downloading = false
                                    result.onSuccess {
                                        modelReady = true; modelSizeMb = lt.modelSizeMb(ctx)
                                    }.onFailure { e -> downloadError = e.message ?: "Ошибка скачивания" }
                                }
                            }) { Text("Скачать модель (~670МБ)") }
                            if (downloadError != null) Text("Ошибка: $downloadError",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            ExpandableSection("Версия приложения") {
                Text(com.davnozdu.autoresponder.update.Updater.currentVersion,
                    style = MaterialTheme.typography.headlineSmall)
                Text("сборка ${com.davnozdu.autoresponder.BuildConfig.VERSION_CODE}"
                    + (if (com.davnozdu.autoresponder.BuildConfig.DEBUG) " · debug" else ""),
                    style = MaterialTheme.typography.bodySmall)
                Text("Проверка последний раз: " +
                    (if (s.lastUpdateCheck > 0)
                        java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(s.lastUpdateCheck))
                     else "не выполнялась"),
                    style = MaterialTheme.typography.bodySmall)
                Text("Само приложение проверяет обновление раз в сутки при открытии настроек. "
                    + "Здесь можно проверить вручную в любой момент.",
                    style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(enabled = !updBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                        updStatus = "Проверяю…"
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                com.davnozdu.autoresponder.update.Updater.check()
                            }
                            s.lastUpdateCheck = System.currentTimeMillis()
                            update = (res as? com.davnozdu.autoresponder.update.UpdateCheck.Available)?.info
                            updStatus = updLabel(res)
                        }
                    }) { Text("Проверить обновления") }
                    // Кнопка установки нужна и здесь: баннер сверху легко пролистать мимо,
                    // а искать его обратно после проверки — лишний шаг.
                    update?.let { u ->
                        Button(enabled = !updBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                            updBusy = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    val f = com.davnozdu.autoresponder.update.Updater.download(ctx, u.apkUrl)
                                    f != null && com.davnozdu.autoresponder.update.Updater.install(ctx, f)
                                }
                                updBusy = false
                                Toast.makeText(ctx,
                                    if (ok) "Устанавливаю…" else "Ошибка обновления", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(if (updBusy) "Загрузка…" else "Обновить до ${u.version}") }
                    }
                }
                if (updStatus.isNotBlank())
                    Text(updStatus, style = MaterialTheme.typography.bodySmall)
                update?.let { u ->
                    if (u.notes.isNotBlank())
                        Text(u.notes, style = MaterialTheme.typography.bodySmall)
                }
            }

            ExpandableSection("Основное", initiallyOpen = true) {
                SwitchRow("Включён", enabled) {
                    enabled = it; s.enabled = it
                    // Постоянное уведомление DND зависит от этого тумблера — иначе оно ждало бы
                    // следующей смены режима и панель расходилась бы с настройкой.
                    if (it) com.davnozdu.autoresponder.notif.AutoNotifications.onDndChanged(ctx)
                    else com.davnozdu.autoresponder.notif.AutoNotifications.cancelDnd(ctx)
                }
                SwitchRow("Отвечать на звонки", respCalls) { respCalls = it; s.respondCalls = it }
                SwitchRow("Отвечать на SMS", respSms) { respSms = it; s.respondSms = it }
                SwitchRow("Уведомления (сводка, статус DND)", notifOn) {
                    notifOn = it; s.notificationsEnabled = it
                    if (!it) com.davnozdu.autoresponder.notif.AutoNotifications.cancelDnd(ctx)
                }
                OutlinedTextField(defLang, { defLang = it.trim(); s.defaultLang = it.trim() },
                    label = { Text("Язык по умолчанию (en/ru/cs)") }, modifier = Modifier.fillMaxWidth())
                Text("На этом языке отвечаем, когда язык входящего определить не удалось — "
                    + "коротким «ок» или одними цифрами. Касается и шаблонов, и LLM.",
                    style = MaterialTheme.typography.bodySmall)
            }

            ExpandableSection("Уведомления о чёрном списке") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(blnMode == 0, { blnMode = 0; s.blNotifMode = 0 }, { Text("Выкл") })
                    FilterChip(blnMode == 1, { blnMode = 1; s.blNotifMode = 1 }, { Text("Через N мин") })
                    FilterChip(blnMode == 2, { blnMode = 2; s.blNotifMode = 2 }, { Text("Сводка за день") })
                }
                if (blnMode == 1) OutlinedTextField(blnDelay, { blnDelay = it; it.toIntOrNull()?.let { v -> s.blNotifDelayMin = v } },
                    label = { Text("Через сколько минут уведомить") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (blnMode == 2) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Время сводки:")
                    OutlinedButton(onClick = { pickTime(ctx, blnDaily) { blnDaily = it; s.blDailyTimeMin = it } }) { Text(fmtMin(blnDaily)) }
                }
            }

            ExpandableSection("Режим отпуска/болезни") {
                var vacationOn by remember { mutableStateOf(s.vacationModeEnabled) }
                SwitchRow("Включить режим отпуска/болезни", vacationOn) {
                    vacationOn = it; s.vacationModeEnabled = it
                }
                Text("Пока включено — работает как обычное «закрыто» (избранные звонят как "
                    + "обычно, чёрный список и скрининг — как всегда), но со своим приветствием "
                    + "ниже, независимо от расписания и режима «Не беспокоить». Одна кнопка на "
                    + "весь отпуск/больничный — не нужно трогать расписание или DND отдельно.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Требует тумблер «Использовать автоответчик: ДА» в секции «Голосовой "
                    + "автоответчик» — иначе закрытые звонки по-прежнему уходят SMS-ответом, "
                    + "без голосового приветствия.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                var vacLang by remember { mutableStateOf(s.vacationDefaultLang) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LangChip("CS", "cs", vacLang) { vacLang = it; s.vacationDefaultLang = it }
                    LangChip("RU", "ru", vacLang) { vacLang = it; s.vacationDefaultLang = it }
                    LangChip("EN", "en", vacLang) { vacLang = it; s.vacationDefaultLang = it }
                }
                Spacer(Modifier.height(8.dp))
                GreetingLangSlot(ctx, scope, "Чешский", "cs",
                    s.vacationGreetingSourceCs, { s.vacationGreetingSourceCs = it },
                    s.vacationGreetingFileCs, { s.vacationGreetingFileCs = it },
                    s.vacationGreetingTextCs, { s.vacationGreetingTextCs = it },
                    s.vacationGreetingLangCs, { s.vacationGreetingLangCs = it },
                    slotPrefix = "vacation")
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "Русский", "ru",
                    s.vacationGreetingSourceRu, { s.vacationGreetingSourceRu = it },
                    s.vacationGreetingFileRu, { s.vacationGreetingFileRu = it },
                    s.vacationGreetingTextRu, { s.vacationGreetingTextRu = it },
                    s.vacationGreetingLangRu, { s.vacationGreetingLangRu = it },
                    slotPrefix = "vacation")
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "English", "en",
                    s.vacationGreetingSourceEn, { s.vacationGreetingSourceEn = it },
                    s.vacationGreetingFileEn, { s.vacationGreetingFileEn = it },
                    s.vacationGreetingTextEn, { s.vacationGreetingTextEn = it },
                    s.vacationGreetingLangEn, { s.vacationGreetingLangEn = it },
                    slotPrefix = "vacation")
            }

            ExpandableSection("Когда «закрыто» (расписание)") {
                SwitchRow("По системному режиму «Не беспокоить»", trigDnd) { trigDnd = it; s.triggerOnDnd = it }
                SwitchRow("По расписанию", trigSched) { trigSched = it; s.triggerOnSchedule = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(schedMode == 0, { schedMode = 0; s.scheduleMode = 0 }, { Text("Окно «закрыто»") })
                    FilterChip(schedMode == 1, { schedMode = 1; s.scheduleMode = 1 }, { Text("Рабочие часы/дни") })
                }
                if (schedMode == 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Работаем с")
                        OutlinedButton(onClick = { pickTime(ctx, workStart) { workStart = it; s.workStartMin = it } }) { Text(fmtMin(workStart)) }
                        Text("до")
                        OutlinedButton(onClick = { pickTime(ctx, workEnd) { workEnd = it; s.workEndMin = it } }) { Text(fmtMin(workEnd)) }
                    }
                    Text("Рабочие дни:", style = MaterialTheme.typography.labelMedium)
                    val days = listOf(2 to "Пн", 3 to "Вт", 4 to "Ср", 5 to "Чт", 6 to "Пт", 7 to "Сб", 1 to "Вс")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        days.forEach { (d, lbl) ->
                            FilterChip(selected = (workDays and (1 shl d)) != 0, onClick = {
                                workDays = workDays xor (1 shl d); s.workDaysMask = workDays
                            }, label = { Text(lbl) })
                        }
                    }
                }
                if (schedMode == 0) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Закрыто с")
                        OutlinedButton(onClick = {
                            pickTime(ctx, startMin) { startMin = it; s.scheduleStartMin = it }
                        }) { Text(fmtMin(startMin)) }
                        Text("до")
                        OutlinedButton(onClick = {
                            pickTime(ctx, endMin) { endMin = it; s.scheduleEndMin = it }
                        }) { Text(fmtMin(endMin)) }
                    }
                    Text(
                        if (startMin > endMin) "Активно ${fmtMin(startMin)} → ${fmtMin(endMin)} (через полночь)"
                        else "Активно ${fmtMin(startMin)} → ${fmtMin(endMin)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            ExpandableSection("Скрининг звонков") {
                var screenOn by remember { mutableStateOf(s.screeningEnabled) }
                // Тумблер «выключать скрининг при DND» меняет screeningEnabled В ФОНЕ
                // (AutoNotifications.onDndChanged), пока приложение свёрнуто — без обновления
                // на возврате экран показывал бы устаревшее положение переключателя (снял DND
                // утром, скрининг реально включился, а UI, открытый с вечера, всё ещё "выкл").
                // Тот же паттерн, что уже чинили для счётчика новых записей. Найдено аудитом.
                val screenLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
                DisposableEffect(screenLifecycleOwner) {
                    val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            screenOn = s.screeningEnabled
                        }
                    }
                    screenLifecycleOwner.lifecycle.addObserver(obs)
                    onDispose { screenLifecycleOwner.lifecycle.removeObserver(obs) }
                }
                SwitchRow("Интерактивный скрининг (Ответить/Отклонить)", screenOn) {
                    screenOn = it; s.screeningEnabled = it
                }
                Text("В настроенное время звонок не от избранного отвечается сам, абоненту "
                    + "играет приветствие и зуммер, а на экране появляется карточка с кнопками "
                    + "«Ответить»/«Отклонить» — экран при этом яркий и видимый, не тихий режим. "
                    + "Проверяется раньше гарнитуры: даже с подключёнными наушниками владелец "
                    + "увидит карточку и сможет ответить с телефона.",
                    style = MaterialTheme.typography.bodySmall)

                var autoScreenDnd by remember { mutableStateOf(s.autoScreeningByDnd) }
                SwitchRow("Выключать при «Не беспокоить», включать обратно при выходе", autoScreenDnd) {
                    autoScreenDnd = it; s.autoScreeningByDnd = it
                    // Включили тумблер, а DND прямо сейчас уже активен — применяем немедленно,
                    // не дожидаясь следующей смены DND (которая может случиться через часы).
                    if (it && com.davnozdu.autoresponder.rules.ClosedState.isDndOn(ctx)) {
                        screenOn = false; s.screeningEnabled = false
                    }
                }
                Text("Пока включён режим «Не беспокоить» — личное время, карточка скрининга не "
                    + "показывается. Как только «Не беспокоить» выключаете — скрининг "
                    + "возвращается сам. Что именно происходит со звонком в это время, решают "
                    + "настройки выше и в разделе «Голосовой автоответчик»: «По системному "
                    + "режиму «Не беспокоить»» должен быть включён (иначе DND вообще не "
                    + "считается «закрыто»), а «Использовать автоответчик: ДА» — включать "
                    + "голос вместо SMS-ответа.",
                    style = MaterialTheme.typography.bodySmall)

                if (autoScreenDnd) Text("Пока включён тумблер выше — окно и дни ниже " +
                    "ИГНОРИРУЮТСЯ: расписанием служит сам «Не беспокоить».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
                var screenStart by remember { mutableStateOf(s.screeningStartMin) }
                var screenEnd by remember { mutableStateOf(s.screeningEndMin) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Активно с")
                    OutlinedButton(onClick = { pickTime(ctx, screenStart) { screenStart = it; s.screeningStartMin = it } }) { Text(fmtMin(screenStart)) }
                    Text("до")
                    OutlinedButton(onClick = { pickTime(ctx, screenEnd) { screenEnd = it; s.screeningEndMin = it } }) { Text(fmtMin(screenEnd)) }
                }
                var screenDays by remember { mutableStateOf(s.screeningWorkDaysMask) }
                Text("Дни:", style = MaterialTheme.typography.labelMedium)
                val screenDaysList = listOf(2 to "Пн", 3 to "Вт", 4 to "Ср", 5 to "Чт", 6 to "Пт", 7 to "Сб", 1 to "Вс")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    screenDaysList.forEach { (d, lbl) ->
                        FilterChip(selected = (screenDays and (1 shl d)) != 0, onClick = {
                            screenDays = screenDays xor (1 shl d); s.screeningWorkDaysMask = screenDays
                        }, label = { Text(lbl) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Кнопка «Перебросить на автоответчик» на карточке — тексты и звук ниже, "
                    + "в секции «Голосовая почта».", style = MaterialTheme.typography.bodySmall)
                var waitMin by remember { mutableStateOf((s.screeningWaitSec / 60).toString()) }
                var vmMaxMin by remember { mutableStateOf((s.voicemailMaxSec / 60).toString()) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(waitMin, { waitMin = it; it.toIntOrNull()?.let { v -> s.screeningWaitSec = (v * 60).coerceIn(5, 300) } },
                        label = { Text("Ждать решения, мин") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(vmMaxMin, { vmMaxMin = it; it.toIntOrNull()?.let { v -> s.voicemailMaxSec = (v * 60).coerceIn(5, 300) } },
                        label = { Text("Запись после переброса, мин") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }

            ExpandableSection("Приветствия") {
                Text("Библиотека приветствий скрининга на трёх языках — свой аудиофайл или "
                    + "текст для синтеза речи на каждый. Язык по умолчанию для всех звонков:",
                    style = MaterialTheme.typography.bodySmall)
                var screenLang by remember { mutableStateOf(s.screeningDefaultLang) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LangChip("CS", "cs", screenLang) { screenLang = it; s.screeningDefaultLang = it }
                    LangChip("RU", "ru", screenLang) { screenLang = it; s.screeningDefaultLang = it }
                    LangChip("EN", "en", screenLang) { screenLang = it; s.screeningDefaultLang = it }
                }
                Spacer(Modifier.height(8.dp))
                GreetingLangSlot(ctx, scope, "Чешский", "cs",
                    s.screeningGreetingSourceCs, { s.screeningGreetingSourceCs = it },
                    s.screeningGreetingFileCs, { s.screeningGreetingFileCs = it },
                    s.screeningGreetingTextCs, { s.screeningGreetingTextCs = it },
                    s.screeningGreetingLangCs, { s.screeningGreetingLangCs = it },
                    s.screeningHoldFileCs, { s.screeningHoldFileCs = it })
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "Русский", "ru",
                    s.screeningGreetingSourceRu, { s.screeningGreetingSourceRu = it },
                    s.screeningGreetingFileRu, { s.screeningGreetingFileRu = it },
                    s.screeningGreetingTextRu, { s.screeningGreetingTextRu = it },
                    s.screeningGreetingLangRu, { s.screeningGreetingLangRu = it },
                    s.screeningHoldFileRu, { s.screeningHoldFileRu = it })
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "English", "en",
                    s.screeningGreetingSourceEn, { s.screeningGreetingSourceEn = it },
                    s.screeningGreetingFileEn, { s.screeningGreetingFileEn = it },
                    s.screeningGreetingTextEn, { s.screeningGreetingTextEn = it },
                    s.screeningGreetingLangEn, { s.screeningGreetingLangEn = it },
                    s.screeningHoldFileEn, { s.screeningHoldFileEn = it })
            }

            ExpandableSection("Голосовая почта (после переброса)") {
                Text("Приветствие после нажатия «Перебросить на автоответчик» или по истечении "
                    + "таймаута скрининга (проигрывается один раз, следом стартует запись):",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                GreetingLangSlot(ctx, scope, "Чешский", "cs",
                    s.voicemailGreetingSourceCs, { s.voicemailGreetingSourceCs = it },
                    s.voicemailGreetingFileCs, { s.voicemailGreetingFileCs = it },
                    s.voicemailGreetingTextCs, { s.voicemailGreetingTextCs = it },
                    s.voicemailGreetingLangCs, { s.voicemailGreetingLangCs = it },
                    slotPrefix = "voicemail")
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "Русский", "ru",
                    s.voicemailGreetingSourceRu, { s.voicemailGreetingSourceRu = it },
                    s.voicemailGreetingFileRu, { s.voicemailGreetingFileRu = it },
                    s.voicemailGreetingTextRu, { s.voicemailGreetingTextRu = it },
                    s.voicemailGreetingLangRu, { s.voicemailGreetingLangRu = it },
                    slotPrefix = "voicemail")
                Spacer(Modifier.height(12.dp))
                GreetingLangSlot(ctx, scope, "English", "en",
                    s.voicemailGreetingSourceEn, { s.voicemailGreetingSourceEn = it },
                    s.voicemailGreetingFileEn, { s.voicemailGreetingFileEn = it },
                    s.voicemailGreetingTextEn, { s.voicemailGreetingTextEn = it },
                    s.voicemailGreetingLangEn, { s.voicemailGreetingLangEn = it },
                    slotPrefix = "voicemail")
            }

            ExpandableSection("Управление по SMS") {
                SwitchRow("Принимать команды с доверенных номеров", smsCmdOn) { smsCmdOn = it; s.smsCommandsOn = it }
                Text("Команды (регистр не важен): STATUS — состояние, OFF — выключить автоответ, "
                    + "ON — включить, PAUSE — пауза до следующего DND, DIGEST — показать сводку. "
                    + "Русские слова тоже понимаются: статус, выкл, вкл, пауза, сводка.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Отправителя SMS подделать несложно, поэтому по умолчанию выключено, "
                    + "а команды принимаются только с номеров из этого списка. Ответ уходит "
                    + "той же SMS на тот же номер.",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newCmdNum, { newCmdNum = it }, label = { Text("Доверенный номер") },
                        modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = {
                        if (newCmdNum.isNotBlank()) {
                            s.addSmsCommandNumber(newCmdNum); smsCmdNums = s.smsCommandNumbers; newCmdNum = ""
                        }
                    }) { Text("+") }
                }
                CanonicalHint(newCmdNum)
                smsCmdNums.forEach { n ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(n)
                        TextButton(onClick = { s.removeSmsCommandNumber(n); smsCmdNums = s.smsCommandNumbers }) { Text("Удалить") }
                    }
                }
                if (smsCmdOn && smsCmdNums.isEmpty()) Text("Список пуст — ни одна команда не будет принята.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            ExpandableSection("Сводка после «Не беспокоить»") {
                SwitchRow("Присылать сводку при выключении режима", digestOn) {
                    digestOn = it; s.digestEnabled = it
                }
                Text("Сколько было звонков и сообщений, пока телефон молчал, и кому вы ещё не "
                    + "ответили сами. Приходит в момент выключения «Не беспокоить», а не в "
                    + "назначенный час: видно, что случилось за только что закончившийся сеанс.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    com.davnozdu.autoresponder.notif.Digest.show(ctx)
                    Toast.makeText(ctx, "Сводка за сутки показана (если было что показать)", Toast.LENGTH_SHORT).show()
                }) { Text("Показать за сутки") }
                Button(onClick = { ctx.startActivity(Intent(ctx, InboxActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("📋 Требуют ответа") }
            }

            ExpandableSection("Тихий час (ночные SMS)") {
                SwitchRow("Не будить SMS ночью", quietOn) { quietOn = it; s.quietHoursOn = it }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("С")
                    OutlinedButton(onClick = { pickTime(ctx, quietStart) { quietStart = it; s.quietStartMin = it } }) { Text(fmtMin(quietStart)) }
                    Text("до")
                    OutlinedButton(onClick = { pickTime(ctx, quietEnd) { quietEnd = it; s.quietEndMin = it } }) { Text(fmtMin(quietEnd)) }
                }
                Text("Звонок ночью отклоняется как обычно, но ответная SMS уходит утром — "
                    + "и одна на номер, сколько бы раз ни звонили. Ошибся номером или звонит "
                    + "из другого часового пояса — не разбудим.",
                    style = MaterialTheme.typography.bodySmall)
                Text("На SMS и сообщения мессенджеров не влияет: человек написал сам, "
                    + "молчание в ответ выглядело бы поломкой.",
                    style = MaterialTheme.typography.bodySmall)
                val held = remember(quietOn) { com.davnozdu.autoresponder.store.HistoryDb.get(ctx).smsHoldCount() }
                if (held > 0) Text("Сейчас придержано: $held", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
            }

            ExpandableSection("Маска стран и SIM") {
                Text("Номеру отвечаем, если он попал в список включённой карты. Отвечает та карта, "
                    + "чьё правило точнее (самый длинный подходящий префикс). Если правил нет — "
                    + "SIM по умолчанию (ниже, в этом же разделе).",
                    style = MaterialTheme.typography.bodySmall)

                // Имя по системе, без номера слота — он уже в подписи тумблера.
                // Карты, которой нет в телефоне, сразу видно: правило для неё работать не будет.
                fun simHint(slot: Int): String =
                    sims.firstOrNull { it.slot == slot }?.name ?: "нет в телефоне"

                SwitchRow("SIM 1 — ${simHint(0)}", sim1On) { sim1On = it; s.sim1Enabled = it }
                if (sim1On) OutlinedTextField(prefixes1,
                    { prefixes1 = it; s.prefixesSim1 = it.split(",").map { p -> p.trim() } },
                    label = { Text("SIM 1 — префиксы, напр. +31") }, modifier = Modifier.fillMaxWidth())

                SwitchRow("SIM 2 — ${simHint(1)}", sim2On) { sim2On = it; s.sim2Enabled = it }
                if (sim2On) OutlinedTextField(prefixes2,
                    { prefixes2 = it; s.prefixesSim2 = it.split(",").map { p -> p.trim() } },
                    label = { Text("SIM 2 — префиксы, напр. +420") }, modifier = Modifier.fillMaxWidth())

                val conflicts = remember(prefixes1, prefixes2, sim1On, sim2On) {
                    if (sim1On && sim2On) s.conflictingPrefixes() else emptyList()
                }
                if (conflicts.isNotEmpty())
                    Text("Один префикс задан обеим картам: ${conflicts.joinToString(", ")}. "
                        + "Такие номера уйдут с SIM по умолчанию. Уберите повтор из одного списка "
                        + "или сделайте одно правило точнее (например +420 против +4).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)

                val activeEmpty = (!sim1On || prefixes1.isBlank()) && (!sim2On || prefixes2.isBlank())
                if (!sim1On && !sim2On)
                    Text("Обе карты выключены — автоответ не сработает.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                else if (activeEmpty)
                    Text("У включённых карт нет префиксов — автоответ не сработает ни для одного номера.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)

                // SIM по умолчанию жила в отдельном разделе «SIM и язык», через четыре чужих
                // раздела от префиксов, и оба раздела ссылались друг на друга. Это одна
                // настройка карт — держим её в одном месте.
                Text("SIM по умолчанию", style = MaterialTheme.typography.titleSmall)
                Text("Для номеров, не попавших ни в одно правило выше.",
                    style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = smsSlot == 0, enabled = sim1On,
                        onClick = { smsSlot = 0; s.smsSlot = 0 }, label = { Text("SIM 1") })
                    FilterChip(selected = smsSlot == 1, enabled = sim2On,
                        onClick = { smsSlot = 1; s.smsSlot = 1 }, label = { Text("SIM 2") })
                }
                if ((smsSlot == 0 && !sim1On) || (smsSlot == 1 && !sim2On))
                    Text("Карта по умолчанию выключена выше — ответы уйдут с включённой.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                if (sims.isEmpty()) Text("SIM не определены (нужно READ_PHONE_STATE)",
                    style = MaterialTheme.typography.bodySmall)
                else sims.forEach { Text(it.label, style = MaterialTheme.typography.bodySmall) }
            }

            ExpandableSection("Избранные (не отвечать)") {
                SwitchRow("Не отвечать звёздным контактам", exStarred) { exStarred = it; s.excludeStarred = it }
                SwitchRow("Не отвечать всем контактам из книги", exContacts) { exContacts = it; s.excludeContacts = it }
                Text("Оба переключателя действуют и на мессенджеры: там контакт ищется по имени "
                    + "из уведомления, потому что номера WhatsApp и Telegram не передают.",
                    style = MaterialTheme.typography.bodySmall)
                SwitchRow("Уважать приоритетных в «Не беспокоить»", respectDnd) { respectDnd = it; s.respectDndPriority = it }
                SwitchRow("При Bluetooth-гарнитуре — не-избранные звонки на автоответчик",
                    headsetForceAnswer) { headsetForceAnswer = it; s.headsetForceAnswer = it }
                Text("Пока подключены Bluetooth-наушники/колонка, звонки не из «Избранных» "
                    + "всегда идут на голосовой автоответчик — независимо от открытых/закрытых "
                    + "часов и режима SMS/голос ниже.",
                    style = MaterialTheme.typography.bodySmall)

                Text("Список один на все каналы: звонки, SMS, WhatsApp, Telegram",
                    style = MaterialTheme.typography.titleSmall)
                Text("Запись — имя из телефонной книги, номер или маска. Номер сверяется с "
                    + "номером звонка или SMS, имя — с именем контакта; в мессенджерах "
                    + "наоборот, потому что номер туда не приходит. Раньше списка было два, "
                    + "и одного человека приходилось вписывать дважды.",
                    style = MaterialTheme.typography.bodySmall)
                Text("@username в уведомление НЕ попадает. Мессенджер подставляет имя, под "
                    + "которым человек записан в вашей телефонной книге («Пётр Новак»). "
                    + "Если контакта в книге нет: Telegram покажет имя из профиля собеседника, "
                    + "WhatsApp — номер в своём формате («+7 900 123-45-67»). Точную строку "
                    + "видно в журнале (from=…) и в истории переписки.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Маска: * — любой текст, ? — один символ. «Мама*» закроет «Мама Прага», "
                    + "«+420*» — все чешские номера.",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newFav, { newFav = it },
                        label = { Text("Имя, номер или маска") },
                        modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (newFav.isNotBlank()) { s.addFavorite(newFav); favorites = s.favorites; newFav = "" }
                    }) { Text("+") }
                }
                CanonicalHint(newFav)
                OutlinedButton(onClick = {
                    contactLauncher.launch(
                        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                }) { Text("Добавить из контактов") }
                OutlinedButton(onClick = {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(
                            ctx, Manifest.permission.READ_CONTACTS) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED) importStarredContacts()
                    else contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                }) { Text("Импортировать избранные контакты из книги") }
                Text("Импорт нужен, только если переключатель «Не отвечать звёздным контактам» "
                    + "выключен, а закрыть надо не всех звёздных, а некоторых: он делает снимок "
                    + "имён, который дальше можно править руками.",
                    style = MaterialTheme.typography.bodySmall)
                favorites.forEach { nm ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        // Показываем, КАК запись будет сопоставляться — иначе номер с припиской
                        // молча сравнивается как имя и правило не срабатывает.
                        val hint = com.davnozdu.autoresponder.rules.NameMatch.describe(nm)
                        Column(Modifier.weight(1f)) {
                            Text(nm)
                            Text(hint, style = MaterialTheme.typography.labelSmall,
                               color = if (hint.startsWith("сравнивается как ИМЯ"))
                                       MaterialTheme.colorScheme.error
                                       else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { s.removeFavorite(nm); favorites = s.favorites }) { Text("Удалить") }
                    }
                }
            }

            ExpandableSection("CRM: статус заказа") {
                Text("Клиент спрашивает «когда будет готов заказ?» — приложение находит его "
                    + "в CRM по номеру телефона и отвечает само: этап заказа и последний "
                    + "статус с датой. Несколько заказов — спросит, про какой. Нужен живой "
                    + "мастер — клиент пишет ДА, и вопрос ложится в карточку заказа.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Номер берётся из SMS и звонка напрямую, а для WhatsApp и Telegram — "
                    + "из телефонной книги по имени отправителя. Нет контакта в книге — "
                    + "в CRM не идём.",
                    style = MaterialTheme.typography.bodySmall)
                SwitchRow("Включить", crmOn) { crmOn = it; s.crmEnabled = it }
                OutlinedTextField(crmUrl, { crmUrl = it; s.crmBaseUrl = it },
                    label = { Text("Адрес CRM (https://…)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(crmToken, { crmToken = it; s.crmToken = it },
                    label = { Text("Токен") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Text("Токен выпускается в CRM: Настройки → Автоответчик. Показывается один раз.",
                    style = MaterialTheme.typography.bodySmall)
                SwitchRow("Отвечать и в рабочее время", crmAlways) { crmAlways = it; s.crmAlwaysAnswer = it }
                Text("Обычный автоответ уходит только когда «закрыто». Статус заказа — не "
                    + "«мы закрыты», и спрашивают о нём чаще всего днём. При включённом "
                    + "переключателе днём отвечаем только известному клиенту и только на "
                    + "вопрос о заказе.",
                    style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = {
                        crmStatus = "Проверяю…"
                        scope.launch {
                            // Причина отказа почти всегда есть в ответе — показываем её,
                            // а не перечисляем всё, что могло пойти не так.
                            val err = withContext(Dispatchers.IO) {
                                com.davnozdu.autoresponder.crm.CrmRoster.check(ctx)
                            }
                            crmStatus = err
                                ?: ("Связь есть. В реестре "
                                    + com.davnozdu.autoresponder.crm.CrmRoster.size(ctx)
                                    + " номеров с активными записями.")
                        }
                    }) { Text("Проверить связь") }
                    OutlinedButton(onClick = {
                        com.davnozdu.autoresponder.crm.CrmRoster.clear(ctx)
                        com.davnozdu.autoresponder.crm.CrmFlow.invalidateAll()
                        crmStatus = "Реестр очищен."
                    }) { Text("Сбросить реестр") }
                }
                if (crmStatus.isNotBlank())
                    Text(crmStatus, style = MaterialTheme.typography.bodySmall)
            }

            ExpandableSection("Лимиты и предупреждение") {
                SwitchRow("Предупреждение перед тишиной (7-е сообщение)", warnOn) { warnOn = it; s.warnEnabled = it }
                Text("После лимита ответов отправить одно системное сообщение: отвечает AI, человек ответит в рабочее время / через N ч. Дальше — тишина до таймаута.",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(maxReplies, { maxReplies = it; it.toIntOrNull()?.let { v -> s.maxReplies = v } },
                        label = { Text("Макс. ответов") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(timeoutH, { timeoutH = it; it.toIntOrNull()?.let { v -> s.timeoutHours = v } },
                        label = { Text("Таймаут, ч") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(maxSeg, { maxSeg = it; it.toIntOrNull()?.let { v -> s.maxSegments = v } },
                    label = { Text("Макс. SMS-сегментов") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(replyDelay, { replyDelay = it; it.toLongOrNull()?.let { v -> s.replyDelayMs = v } },
                    label = { Text("Задержка перед авто-ответом, мс") }, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Пауза перед отправкой SMS (звонок и SMS). По умолчанию 1500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(batchWait, { batchWait = it; it.toLongOrNull()?.let { v -> s.batchWaitMs = v * 1000 } },
                    label = { Text("Сборка сообщений: ждать тишины, сек") }, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Клиент часто пишет несколько сообщений подряд — каждое новое откладывает ответ ещё на это время, отвечаем один раз на всё сразу. 0 — отвечать сразу. По умолчанию 180 (3 мин)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(notifAge, { notifAge = it; it.toIntOrNull()?.let { v -> s.notifMaxAgeMin = v } },
                    label = { Text("Не отвечать на сообщения старше, мин") }, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Защита от старых/восстановленных после перезагрузки. По умолчанию 5") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }

            ExpandableSection("Шаблоны — ответ БЕЗ LLM (заглушка)") {
                Text("Этот текст уходит, когда LLM не отработала: выключена, нет интернета, не задана "
                    + "модель/ключ, ошибка или пустой ответ. Промпты тут ни при чём — причина всегда "
                    + "пишется в Журнал строкой «Ответ шаблоном».",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(tplRu, { tplRu = it; s.setTemplate("ru", it) }, label = { Text("RU") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tplCs, { tplCs = it; s.setTemplate("cs", it) }, label = { Text("CS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tplEn, { tplEn = it; s.setTemplate("en", it) }, label = { Text("EN") }, modifier = Modifier.fillMaxWidth())
                Text("Предупреждение перед тишиной (тоже без LLM). {hours} — часы таймаута.",
                    style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(warnRu, { warnRu = it; s.setWarnTemplate("ru", it) }, label = { Text("RU (предупреждение)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(warnCs, { warnCs = it; s.setWarnTemplate("cs", it) }, label = { Text("CS (предупреждение)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(warnEn, { warnEn = it; s.setWarnTemplate("en", it) }, label = { Text("EN (предупреждение)") }, modifier = Modifier.fillMaxWidth())
            }

            ExpandableSection("LLM — основная модель") {
                SwitchRow("Использовать LLM", llmOn) { llmOn = it; s.llmEnabled = it }
                Text("Режим работы", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("cloud" to "Облако", "local" to "Локально", "auto" to "Авто").forEach { (value, label) ->
                        FilterChip(selected = llmMode == value, onClick = {
                            llmMode = value; s.llmMode = value
                            if (value == "cloud") scope.launch(Dispatchers.IO) {
                                com.davnozdu.autoresponder.llm.LocalTextModel.release()
                            }
                        }, label = { Text(label) })
                    }
                }
                Text("Авто: облако при доступной сети; при ошибке или отсутствии интернета — локальная модель. " +
                    "После сбоя облако повторяется при следующем запросе, но не чаще чем через 2 минуты. " +
                    "Фоновых проверок сети нет.", style = MaterialTheme.typography.bodySmall)
                SwitchRow("Ускорение Gemma через GPU", localGpu) {
                    localGpu = it; s.llmLocalGpu = it
                    scope.launch(Dispatchers.IO) { com.davnozdu.autoresponder.llm.LocalTextModel.resetBackend() }
                }
                Text("При ошибке запуска GPU приложение автоматически попробует CPU. " +
                    "После проверки на этом телефоне ускорение можно оставить включённым.",
                    style = MaterialTheme.typography.bodySmall)
                Text(if (localReady) "Gemma 4 E2B установлена (${com.davnozdu.autoresponder.llm.LocalTextModel.sizeMb(ctx)} МБ)"
                    else "Gemma 4 E2B не установлена (загрузка ~2,6 ГБ с Hugging Face)",
                    style = MaterialTheme.typography.bodySmall)
                if (localDownloading) {
                    LinearProgressIndicator(progress = { (localProgress / 2_588_147_712f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth())
                    Text("Скачано ${localProgress / (1024 * 1024)} из 2468 МБ", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !localDownloading && !localReady, onClick = {
                        localDownloading = true
                        localStatus = "Скачивание…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    com.davnozdu.autoresponder.llm.LocalTextModel.download(ctx) { done, _ ->
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            localProgress = done
                                        }
                                    }
                                }
                            }
                            localDownloading = false
                            localReady = com.davnozdu.autoresponder.llm.LocalTextModel.isReady(ctx)
                            localStatus = result.fold({ "Модель готова" }, { "Ошибка: ${it.message}" })
                        }
                    }) { Text("Скачать модель") }
                    if (localReady) TextButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                com.davnozdu.autoresponder.llm.LocalTextModel.delete(ctx)
                            }
                            localReady = false
                            localStatus = "Модель удалена"
                        }
                    }) { Text("Удалить") }
                }
                if (localStatus.isNotBlank()) Text(localStatus, style = MaterialTheme.typography.bodySmall)
                Button(onClick = { ctx.startActivity(Intent(ctx, LlmChatActivity::class.java)) }) {
                    Text("Чат с LLM")
                }
                SwitchRow("Режим размышления (reasoning)", llmThink) { llmThink = it; s.llmThink = it }
                Text(if (llmThink)
                    "Вкл: модель думает (большой бюджет токенов, таймаут до 95с), ответ обрезается под лимит SMS. Для reasoning-моделей (deepseek и т.п.)."
                    else "Выкл: прямой краткий ответ, быстрый фолбэк ~13с. Подходит всем моделям (рекомендуется, напр. gemma).",
                    style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("ollama", "openai", "gemini", "deepseek").forEach { p ->
                        FilterChip(selected = provider == p, onClick = {
                            if (provider != p) {
                                provider = p; s.llmProvider = p
                                baseUrl = LlmFactory.defaultBaseUrl(p); s.llmBaseUrl = baseUrl
                                // Модель принадлежит провайдеру: имя от прежнего (например
                                // gemma4:31b из Ollama) на новом API не существует, запрос падает
                                // и ответ молча уходит офлайн-шаблоном. Чистим выбор.
                                model = ""; s.llmModel = ""; models = emptyList()
                                status = "Провайдер изменён — выберите модель заново"
                            }
                        }, label = { Text(if (p == "deepseek") "DSeek" else p) })
                    }
                }
                OutlinedTextField(baseUrl, { baseUrl = it; s.llmBaseUrl = it },
                    label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(apiKey, { apiKey = it; s.llmApiKey = it },
                    label = { Text("API key (для облака)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it; s.llmModel = it },
                    label = { Text("Модель") }, modifier = Modifier.fillMaxWidth())
                // Частая ошибка: имя модели из Ollama («gemma3:27b») оставлено при облачном
                // провайдере — запрос падает, и ответ уходит офлайн-шаблоном.
                if (llmMode != "local" && model.isBlank())
                    Text("Модель не выбрана — этот канал работать не будет.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                else if (llmMode != "local" && provider != "ollama" && model.contains(":"))
                    Text("«$model» выглядит как имя модели Ollama, а провайдер — $provider. "
                        + "Нажмите «Запросить все модели» и выберите из списка.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                OutlinedTextField(llmCap, { llmCap = it; it.toIntOrNull()?.let { v -> s.llmDailyCap = v } },
                    label = { Text("Лимит LLM в день (0 = без лимита)") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Button(onClick = {
                    status = "Запрашиваю модели…"
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            try {
                                Result.success(LlmFactory.create(LlmConfig(provider, baseUrl, apiKey, model)).listModels())
                            } catch (e: Exception) { Result.failure<List<String>>(e) }
                        }
                        res.onSuccess { list ->
                            models = list
                            status = if (list.isEmpty()) "Пусто: сервер ответил, но моделей нет (проверьте URL/ключ)"
                                     else "Найдено моделей: ${list.size}"
                        }.onFailure { e ->
                            models = emptyList()
                            status = "Ошибка: ${e.javaClass.simpleName}: ${e.message}"
                        }
                    }
                }) { Text("Запросить все модели") }
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                models.forEach { m ->
                    TextButton(onClick = { model = m; s.llmModel = m }) { Text(m) }
                }
            }

            ExpandableSection("LLM — резервная модель") {
                SwitchRow("Использовать резервную", llm2On) { llm2On = it; s.llm2Enabled = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("ollama", "openai", "gemini", "deepseek").forEach { p ->
                        FilterChip(selected = provider2 == p, onClick = {
                            if (provider2 != p) {
                                provider2 = p; s.llm2Provider = p
                                baseUrl2 = LlmFactory.defaultBaseUrl(p); s.llm2BaseUrl = baseUrl2
                                model2 = ""; s.llm2Model = ""; models2 = emptyList()
                                status2 = "Провайдер изменён — выберите модель заново"
                            }
                        }, label = { Text(if (p == "deepseek") "DSeek" else p) })
                    }
                }
                OutlinedTextField(baseUrl2, { baseUrl2 = it; s.llm2BaseUrl = it },
                    label = { Text("Base URL (резерв)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(apiKey2, { apiKey2 = it; s.llm2ApiKey = it },
                    label = { Text("API key (резерв)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model2, { model2 = it; s.llm2Model = it },
                    label = { Text("Модель (резерв)") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    status2 = "Запрашиваю модели…"
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            try { Result.success(LlmFactory.create(LlmConfig(provider2, baseUrl2, apiKey2, model2)).listModels()) }
                            catch (e: Exception) { Result.failure<List<String>>(e) }
                        }
                        res.onSuccess { list -> models2 = list
                            status2 = if (list.isEmpty()) "Пусто (проверьте URL/ключ)" else "Найдено: ${list.size}"
                        }.onFailure { e -> models2 = emptyList(); status2 = "Ошибка: ${e.message}" }
                    }
                }) { Text("Запросить модели (резерв)") }
                if (status2.isNotBlank()) Text(status2, style = MaterialTheme.typography.bodySmall)
                models2.forEach { m -> TextButton(onClick = { model2 = m; s.llm2Model = m }) { Text(m) } }
            }

            ExpandableSection("Промпты AI") {
                OutlinedTextField(aiPrefix, { aiPrefix = it; s.aiPrefix = it },
                    label = { Text("Префикс (пометка ИИ)") }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true)
                OutlinedTextField(promptSms, { promptSms = it; s.promptSms = it },
                    label = { Text("Промпт для SMS") }, modifier = Modifier.fillMaxWidth(),
                    minLines = 3)
                OutlinedTextField(promptCall, { promptCall = it; s.promptCall = it },
                    label = { Text("Промпт для звонков") }, modifier = Modifier.fillMaxWidth(),
                    minLines = 3)
                OutlinedTextField(bizInfo, { bizInfo = it; s.businessInfo = it },
                    label = { Text("Факты о компании (база знаний)") }, modifier = Modifier.fillMaxWidth(),
                    minLines = 3)
                TextButton(onClick = {
                    promptSms = com.davnozdu.autoresponder.data.Settings.DEF_PROMPT_SMS
                    promptCall = com.davnozdu.autoresponder.data.Settings.DEF_PROMPT_CALL
                    aiPrefix = com.davnozdu.autoresponder.data.Settings.DEF_AI_PREFIX
                    bizInfo = com.davnozdu.autoresponder.data.Settings.DEF_BUSINESS_INFO
                    s.promptSms = promptSms; s.promptCall = promptCall; s.aiPrefix = aiPrefix; s.businessInfo = bizInfo
                }) { Text("Сбросить промпты по умолчанию") }
            }

            ExpandableSection("Файл «О компании» (.md)") {
                Text(when {
                    aboutSrc == null -> "Не задан. Приоритет: загруженный .md → /sdcard/AutoResponder/about.md → «Факты о компании»."
                    aboutSrc!!.contains("/files/") -> "Активен загруженный файл (в приложении). Он важнее полей выше."
                    else -> "Активен файл: $aboutSrc"
                }, style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { mdLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth()) { Text("Загрузить .md") }
                    OutlinedButton(onClick = {
                        com.davnozdu.autoresponder.store.AboutInfo.saveAppCopy(ctx, null)
                        aboutSrc = com.davnozdu.autoresponder.store.AboutInfo.source(ctx)
                        Toast.makeText(ctx, "Загруженный файл удалён", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Убрать загруженный файл") }
                }
            }

            ExpandableSection("Прайс-лист (цены как факты)") {
                Text("Цену модель НЕ придумывает: код подставляет в промпт строки прайса, "
                    + "а нет подходящей — запрещает называть цифру и велит сказать, что "
                    + "мастер уточнит после диагностики.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Формат CSV, одна услуга в строке: устройство;услуга;цена;срок. "
                    + "«#» — комментарий. Пример: iPhone 12;замена экрана;3500 Kč;1 день",
                    style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { priceLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Загрузить CSV") }
                    if (priceSrc != null) OutlinedButton(onClick = {
                        com.davnozdu.autoresponder.store.Prices.saveAppCopy(ctx, null)
                        priceSrc = com.davnozdu.autoresponder.store.Prices.source(ctx)
                        priceCount = com.davnozdu.autoresponder.store.Prices.rows(ctx).size
                    }, modifier = Modifier.fillMaxWidth()) { Text("Убрать загруженную копию") }
                }
                Text(priceSrc?.let { "Источник: $it ($priceCount строк)" }
                    ?: "Прайс не задан — цены в ответах не называются. "
                       + "Можно положить файл в ${com.davnozdu.autoresponder.store.Prices.PUBLIC_PATH}",
                    style = MaterialTheme.typography.bodySmall)
            }

            ExpandableSection("Праздники (гос. выходные)") {
                SwitchRow("Учитывать праздники", holOn) { holOn = it; s.holidaysEnabled = it }
                Text(when {
                    !holOn -> "Выключено. Включите и загрузите список — LLM будет знать, когда офис закрыт (только по договорённости)."
                    holSrc == null -> "Включено, но список не загружен. Загрузите .txt или положите /sdcard/AutoResponder/holidays.txt"
                    holSrc!!.contains("/files/") -> "Активен загруженный список (в приложении)."
                    else -> "Активен файл: $holSrc"
                }, style = MaterialTheme.typography.bodySmall)
                Text("Формат: одна дата в строке. MM-DD — ежегодно (01-01 Новый год); YYYY-MM-DD — конкретная дата (2026-04-06 Пасха). # — комментарий.",
                    style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { holLauncher.launch(arrayOf("text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Загрузить список") }
                    OutlinedButton(onClick = {
                        com.davnozdu.autoresponder.store.Holidays.saveAppCopy(ctx, null)
                        holSrc = com.davnozdu.autoresponder.store.Holidays.source(ctx)
                        Toast.makeText(ctx, "Загруженный список удалён", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Убрать загруженный список") }
                }
            }

            ExpandableSection("Планировщик: ежедневный бэкап") {
                Text("Копия базы истории (контекст для LLM) в /sdcard/AutoResponder/backups с ротацией.",
                    style = MaterialTheme.typography.bodySmall)
                SwitchRow("Ежедневный бэкап", backupOn) {
                    backupOn = it; s.backupEnabled = it
                    if (it) com.davnozdu.autoresponder.store.Backup.schedule(ctx)
                    else com.davnozdu.autoresponder.store.Backup.cancel(ctx)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(backupKeep, { backupKeep = it; it.toIntOrNull()?.let { v -> s.backupKeep = v } },
                        label = { Text("Хранить копий") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(backupHour, { backupHour = it; it.toIntOrNull()?.let { v -> s.backupHour = v.coerceIn(0,23); com.davnozdu.autoresponder.store.Backup.schedule(ctx) } },
                        label = { Text("Час (0-23)") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Button(onClick = {
                    scope.launch {
                        val f = withContext(Dispatchers.IO) { com.davnozdu.autoresponder.store.Backup.run(ctx) }
                        backups = com.davnozdu.autoresponder.store.Backup.list()
                        Toast.makeText(ctx, if (f != null) "Бэкап сохранён: ${f.name}" else "Ошибка бэкапа (нужен доступ к файлам)", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Сделать бэкап сейчас") }
                if (backups.isEmpty()) Text("Копий пока нет", style = MaterialTheme.typography.bodySmall)
                backups.take(12).forEach { bk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${bk.name} (${bk.length()/1024} КБ)", style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { com.davnozdu.autoresponder.store.Backup.restore(ctx, bk) }
                                Toast.makeText(ctx, if (ok) "Восстановлено ✓" else "Ошибка восстановления", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Восстановить") }
                    }
                }
            }

            ExpandableSection("Разрешения и роли") {
                Button(onClick = {
                    val perms = arrayOf(
                        Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS,
                        Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS,
                        Manifest.permission.POST_NOTIFICATIONS)
                    val missing = perms.filter {
                        ctx.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
                    if (missing.isEmpty())
                        Toast.makeText(ctx, "Все разрешения уже выданы ✓", Toast.LENGTH_SHORT).show()
                    else permLauncher.launch(missing.toTypedArray())
                }) { Text("Выдать разрешения") }
                Button(onClick = {
                    val rm = ctx.getSystemService(RoleManager::class.java)
                    when {
                        rm == null || !rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) ->
                            Toast.makeText(ctx, "Роль недоступна на этом устройстве", Toast.LENGTH_SHORT).show()
                        rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) ->
                            Toast.makeText(ctx, "Уже назначено приложением скрининга ✓", Toast.LENGTH_SHORT).show()
                        else -> roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    }
                }) { Text("Стать приложением скрининга звонков") }
                Button(onClick = {
                    ctx.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("Доступ к уведомлениям") }
                Button(onClick = {
                    val pm = ctx.getSystemService(android.os.PowerManager::class.java)
                    if (pm != null && pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                        Toast.makeText(ctx, "Оптимизация батареи уже отключена ✓", Toast.LENGTH_SHORT).show()
                    } else try {
                        ctx.startActivity(Intent(
                            AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            android.net.Uri.parse("package:" + ctx.packageName)))
                    } catch (e: Exception) {
                        ctx.startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }) { Text("Отключить оптимизацию батареи") }
            }

            ExpandableSection("Списки и приложения") {
                Button(onClick = { ctx.startActivity(Intent(ctx, StatusActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("✅ Состояние (проверка готовности)") }
                Button(onClick = { ctx.startActivity(Intent(ctx, InboxActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("📋 Требуют ответа") }
                Button(onClick = { ctx.startActivity(Intent(ctx, HistoryActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("💬 История общения") }
                Button(onClick = { ctx.startActivity(Intent(ctx, HistoryChatActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("🤖 История запросов (чат с AI)") }
                Button(onClick = { ctx.startActivity(Intent(ctx, LlmChatActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("🤖 Чат с LLM — проверка настроек") }
                Button(onClick = { ctx.startActivity(Intent(ctx, BlacklistActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("🚫 Чёрный список") }
                Button(onClick = { ctx.startActivity(Intent(ctx, AppPickerActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("📱 Приложения для автоответа") }
                Button(onClick = { ctx.startActivity(Intent(ctx, MsgrAppsActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth()) { Text("🎙️ Запись звонков в мессенджерах") }
            }

            ExpandableSection("Импорт / экспорт настроек") {
                SwitchRow("Выгружать API-ключи LLM", exportKeys) { exportKeys = it; s.exportSecrets = it }
                Text(if (exportKeys)
                    "Ключи попадут в буфер обмена / файл в открытом виде — включайте только для переноса на своё устройство."
                    else "Ключи LLM не выгружаются (безопасно). На новом устройстве введите их вручную.",
                    style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("autoresp", s.exportJson(exportKeys)))
                        Toast.makeText(ctx, "Скопировано в буфер", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Копировать настройки") }
                    OutlinedButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""
                        if (txt.isNotBlank() && s.importJson(txt)) {
                            Toast.makeText(ctx, "Загружено из буфера", Toast.LENGTH_SHORT).show()
                            (ctx as? Activity)?.recreate()
                        } else Toast.makeText(ctx, "В буфере нет валидных настроек", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Вставить настройки") }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { exportFileLauncher.launch("autoresp-settings.json") }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить в файл") }
                    OutlinedButton(onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Загрузить из файла") }
                }
            }

            ExpandableSection("Журнал") {
                var logText by remember { mutableStateOf(EventLog(ctx).all()) }
                var logFileOn by remember { mutableStateOf(s.logToFile) }
                var logSize by remember { mutableStateOf(com.davnozdu.autoresponder.data.LogFile.sizeBytes()) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { logText = EventLog(ctx).all() }) { Text("Обновить") }
                    OutlinedButton(onClick = { EventLog(ctx).clear(); logText = "" }) { Text("Очистить") }
                }
                SwitchRow("Писать журнал в файл", logFileOn) { logFileOn = it; s.logToFile = it }
                Text("В памяти журнал живёт до перезагрузки. Файл нужен, когда разбираться "
                    + "приходится через сутки: «почему клиенту не ответили вчера вечером».",
                    style = MaterialTheme.typography.bodySmall)
                Text("${com.davnozdu.autoresponder.data.LogFile.DIR} — по файлу на сутки, "
                    + "хранится ${s.logKeepDays} дней, сейчас ${logSize / 1024} КБ",
                    style = MaterialTheme.typography.bodySmall)
                if (logSize > 0) OutlinedButton(onClick = {
                    com.davnozdu.autoresponder.data.LogFile.clear(); logSize = 0
                }) { Text("Удалить файлы журнала") }
                Text(logText.ifBlank { "пусто" }, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(24.dp))
            } // CompositionLocalProvider
        }
    }
}

/** Копирует выбранный аудиофайл приветствия в приватную папку и возвращает путь. */
private fun importGreetingFile(ctx: Context, uri: android.net.Uri, slot: String = "greeting_src"): String? =
    com.davnozdu.autoresponder.data.AudioImport.importFromUri(ctx, uri, slot)

@Composable
private fun StatusOverviewCard(
    enabled: Boolean,
    calls: Boolean,
    sms: Boolean,
    notifications: Boolean,
    onStatus: () -> Unit,
    onInbox: () -> Unit,
    onHistory: () -> Unit
) {
    val tone = if (enabled) MaterialTheme.colorScheme.primaryContainer
               else MaterialTheme.colorScheme.surfaceVariant
    val toneContent = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant
    val title = if (enabled) "Автоответчик работает" else "Автоответчик выключен"
    val subtitle = if (enabled) "Новые звонки и сообщения обрабатываются по правилам"
                   else "Включите автоответчик в разделе «Основное»"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = tone)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (enabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(12.dp).size(24.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge,
                        color = toneContent)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = toneContent.copy(alpha = .78f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Звонки", calls)
                StatusPill("SMS", sms)
                StatusPill("Сводка", notifications)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = onStatus, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Security, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Состояние")
                    }
                    FilledTonalButton(onClick = onInbox, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Входящие")
                    }
                }
                FilledTonalButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.History, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("История")
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, on: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.surface.copy(alpha = .72f)
                else MaterialTheme.colorScheme.surface.copy(alpha = .35f)
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (on) "●" else "○", style = MaterialTheme.typography.labelSmall,
                color = if (on) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Е и Ё — по вводу одна и та же буква для пользователя (раскладка обычно не даёт лёгкого
 *  доступа к Ё), а обычный String.contains их различает. Сводим обе к Е перед сравнением —
 *  и в самом запросе, и в заголовках реестра — так «черный список» находит «Чёрный список». */
private fun searchFold(s: String): String = s.lowercase().replace('ё', 'е')

/** Заголовок настройки → секция, где она лежит — для поиска по настройкам (строка поиска
 *  вверху экрана). Реестр ведётся вручную: в проекте нет инфраструктуры для автосбора текста
 *  из дерева Compose. При добавлении новой настройки — добавьте строку сюда же. */
private data class SettingSearchEntry(val label: String, val section: String)

private val settingsSearchIndex = listOf(
    SettingSearchEntry("Записи автоответчика", "Голосовой автоответчик"),
    SettingSearchEntry("Использовать автоответчик (закрытый режим)", "Голосовой автоответчик"),
    SettingSearchEntry("Приветствие: текст или файл", "Голосовой автоответчик"),
    SettingSearchEntry("Секунд на сообщение клиента", "Голосовой автоответчик"),
    SettingSearchEntry("Тихий режим", "Голосовой автоответчик"),
    SettingSearchEntry("Вибрация при автоответе", "Голосовой автоответчик"),
    SettingSearchEntry("Интервал вибрации", "Голосовой автоответчик"),
    SettingSearchEntry("Дешифровка записей, API key, модель Whisper", "Дешифровка записей (речь → текст)"),
    SettingSearchEntry("Локально (Parakeet), скачать модель офлайн", "Дешифровка записей (речь → текст)"),
    SettingSearchEntry("Локально (Gemma 4), дешифровка аудио", "Дешифровка записей (речь → текст)"),
    SettingSearchEntry("Проверить обновления", "Версия приложения"),
    SettingSearchEntry("Включён", "Основное"),
    SettingSearchEntry("Отвечать на звонки", "Основное"),
    SettingSearchEntry("Отвечать на SMS", "Основное"),
    SettingSearchEntry("Уведомления (сводка, статус DND)", "Основное"),
    SettingSearchEntry("Язык по умолчанию", "Основное"),
    SettingSearchEntry("Уведомления о чёрном списке", "Уведомления о чёрном списке"),
    SettingSearchEntry("Время сводки", "Уведомления о чёрном списке"),
    SettingSearchEntry("Включить режим отпуска/болезни", "Режим отпуска/болезни"),
    SettingSearchEntry("Приветствие отпуска/болезни (CS/RU/EN)", "Режим отпуска/болезни"),
    SettingSearchEntry("По системному режиму «Не беспокоить»", "Когда «закрыто» (расписание)"),
    SettingSearchEntry("По расписанию", "Когда «закрыто» (расписание)"),
    SettingSearchEntry("Рабочие часы и дни", "Когда «закрыто» (расписание)"),
    SettingSearchEntry("Закрыто с — до", "Когда «закрыто» (расписание)"),
    SettingSearchEntry("Интерактивный скрининг (Ответить/Отклонить)", "Скрининг звонков"),
    SettingSearchEntry("Выключать скрининг при «Не беспокоить»", "Скрининг звонков"),
    SettingSearchEntry("Активно с — до (скрининг)", "Скрининг звонков"),
    SettingSearchEntry("Дни скрининга", "Скрининг звонков"),
    SettingSearchEntry("Ждать решения, мин", "Скрининг звонков"),
    SettingSearchEntry("Запись после переброса, мин", "Скрининг звонков"),
    SettingSearchEntry("Перебросить на автоответчик", "Скрининг звонков"),
    SettingSearchEntry("Приветствия скрининга (CS/RU/EN)", "Приветствия"),
    SettingSearchEntry("Файл «после приветствия» (hold)", "Приветствия"),
    SettingSearchEntry("Голосовая почта — приветствие (CS/RU/EN)", "Голосовая почта (после переброса)"),
    SettingSearchEntry("Принимать команды с доверенных номеров", "Управление по SMS"),
    SettingSearchEntry("Доверенный номер", "Управление по SMS"),
    SettingSearchEntry("Присылать сводку при выключении DND", "Сводка после «Не беспокоить»"),
    SettingSearchEntry("Не будить SMS ночью", "Тихий час (ночные SMS)"),
    SettingSearchEntry("Тихий час — с до", "Тихий час (ночные SMS)"),
    SettingSearchEntry("SIM 1 — префиксы", "Маска стран и SIM"),
    SettingSearchEntry("SIM 2 — префиксы", "Маска стран и SIM"),
    SettingSearchEntry("SIM по умолчанию", "Маска стран и SIM"),
    SettingSearchEntry("Не отвечать звёздным контактам", "Избранные (не отвечать)"),
    SettingSearchEntry("Не отвечать всем контактам из книги", "Избранные (не отвечать)"),
    SettingSearchEntry("Уважать приоритетных в «Не беспокоить»", "Избранные (не отвечать)"),
    SettingSearchEntry("Bluetooth-гарнитура — на автоответчик", "Избранные (не отвечать)"),
    SettingSearchEntry("Добавить из контактов", "Избранные (не отвечать)"),
    SettingSearchEntry("Импортировать избранные контакты", "Избранные (не отвечать)"),
    SettingSearchEntry("CRM: включить", "CRM: статус заказа"),
    SettingSearchEntry("Адрес CRM", "CRM: статус заказа"),
    SettingSearchEntry("Токен CRM", "CRM: статус заказа"),
    SettingSearchEntry("CRM отвечать и в рабочее время", "CRM: статус заказа"),
    SettingSearchEntry("Предупреждение перед тишиной", "Лимиты и предупреждение"),
    SettingSearchEntry("Макс. ответов", "Лимиты и предупреждение"),
    SettingSearchEntry("Таймаут, ч", "Лимиты и предупреждение"),
    SettingSearchEntry("Макс. SMS-сегментов", "Лимиты и предупреждение"),
    SettingSearchEntry("Задержка перед авто-ответом", "Лимиты и предупреждение"),
    SettingSearchEntry("Сборка сообщений: ждать тишины (батчинг)", "Лимиты и предупреждение"),
    SettingSearchEntry("Не отвечать на сообщения старше", "Лимиты и предупреждение"),
    SettingSearchEntry("Шаблоны ответа без LLM (RU/CS/EN)", "Шаблоны — ответ БЕЗ LLM (заглушка)"),
    SettingSearchEntry("Использовать LLM", "LLM — основная модель"),
    SettingSearchEntry("Режим LLM: облако, локально, авто", "LLM — основная модель"),
    SettingSearchEntry("Скачать Gemma 4 E2B", "LLM — основная модель"),
    SettingSearchEntry("Ускорение Gemma через GPU", "LLM — основная модель"),
    SettingSearchEntry("Чат с LLM", "LLM — основная модель"),
    SettingSearchEntry("Режим размышления (reasoning)", "LLM — основная модель"),
    SettingSearchEntry("Base URL", "LLM — основная модель"),
    SettingSearchEntry("API key", "LLM — основная модель"),
    SettingSearchEntry("Модель LLM", "LLM — основная модель"),
    SettingSearchEntry("Лимит LLM в день", "LLM — основная модель"),
    SettingSearchEntry("Использовать резервную LLM", "LLM — резервная модель"),
    SettingSearchEntry("Префикс (пометка ИИ)", "Промпты AI"),
    SettingSearchEntry("Промпт для SMS", "Промпты AI"),
    SettingSearchEntry("Промпт для звонков", "Промпты AI"),
    SettingSearchEntry("Факты о компании (база знаний)", "Промпты AI"),
    SettingSearchEntry("Файл «О компании» (.md)", "Файл «О компании» (.md)"),
    SettingSearchEntry("Прайс-лист / цены", "Прайс-лист (цены как факты)"),
    SettingSearchEntry("Учитывать праздники", "Праздники (гос. выходные)"),
    SettingSearchEntry("Ежедневный бэкап", "Планировщик: ежедневный бэкап"),
    SettingSearchEntry("Сделать бэкап сейчас", "Планировщик: ежедневный бэкап"),
    SettingSearchEntry("Восстановить бэкап", "Планировщик: ежедневный бэкап"),
    SettingSearchEntry("Выдать разрешения", "Разрешения и роли"),
    SettingSearchEntry("Стать приложением скрининга звонков", "Разрешения и роли"),
    SettingSearchEntry("Доступ к уведомлениям", "Разрешения и роли"),
    SettingSearchEntry("Отключить оптимизацию батареи", "Разрешения и роли"),
    SettingSearchEntry("Чёрный список", "Списки и приложения"),
    SettingSearchEntry("Состояние (проверка готовности)", "Списки и приложения"),
    SettingSearchEntry("История общения", "Списки и приложения"),
    SettingSearchEntry("История запросов (чат с AI)", "Списки и приложения"),
    SettingSearchEntry("Чат с LLM — проверка настроек", "Списки и приложения"),
    SettingSearchEntry("Приложения для автоответа", "Списки и приложения"),
    SettingSearchEntry("Выгружать API-ключи LLM", "Импорт / экспорт настроек"),
    SettingSearchEntry("Копировать / вставить настройки", "Импорт / экспорт настроек"),
    SettingSearchEntry("Сохранить настройки в файл", "Импорт / экспорт настроек"),
    SettingSearchEntry("Писать журнал в файл", "Журнал"),
)

/** Общее для всех [ExpandableSection] состояние «раскрыта/свёрнута» — вынесено из локального
 *  rememberSaveable(title) в общую карту, чтобы поиск по настройкам мог раскрыть нужную секцию
 *  извне, не зная о ней ничего, кроме заголовка. Ключ — [title]. Побочный эффект: состояние
 *  больше не переживает смерть процесса (было — rememberSaveable), только смену конфигурации
 *  в рамках живого процесса — для экрана настроек, который не поворачивается, это не заметно. */
private val LocalSectionOpen = staticCompositionLocalOf<androidx.compose.runtime.snapshots.SnapshotStateMap<String, Boolean>> {
    mutableStateMapOf()
}

/** Одна общая на весь экран BringIntoViewRequester-регистрация по заголовку секции — так поиск
 *  по настройкам может прокрутить именно к найденной карточке. Обычный (не snapshot) Map: сами
 *  BringIntoViewRequester-объекты не меняются, только читаются по клику на результат поиска — не
 *  часть состояния композиции, просто кэш объектов. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private val LocalSectionRequesters = staticCompositionLocalOf<MutableMap<String, BringIntoViewRequester>> {
    mutableMapOf()
}

/** Заголовок секции, которую нужно на секунду подсветить рамкой после прыжка из поиска —
 *  null, если сейчас никого подсвечивать не нужно. */
private val LocalHighlightedSection = compositionLocalOf<String?> { null }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ExpandableSection(
    title: String,
    initiallyOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val sectionOpen = LocalSectionOpen.current
    val open = sectionOpen[title] ?: initiallyOpen
    val requesters = LocalSectionRequesters.current
    val requester = remember { BringIntoViewRequester() }
    // .current читается ЗДЕСЬ, в теле композируемой функции — SideEffect принимает обычную
    // (не @Composable) лямбду, внутри неё LocalSectionRequesters.current вызвать нельзя (даже
    // как побочный эффект): это и было причиной ошибки компиляции "@Composable invocations
    // can only happen from the context of a @Composable function".
    SideEffect { requesters[title] = requester }
    val highlighted = LocalHighlightedSection.current == title
    Card(
        Modifier.fillMaxWidth().animateContentSize()
            .bringIntoViewRequester(requester)
            .then(if (highlighted)
                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                  else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { sectionOpen[title] = !open },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)) {
                    Icon(sectionIcon(title), contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (open) "Свернуть" else "Развернуть",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open) content()
        }
    }
}

/** Выбор явного языка TTS-приветствия — "" (Авто) полагается на язык устройства, что
 *  ненадёжно, если у движка TTS нет для него голоса (см. Greeting.synthTts). */
@Composable
internal fun LangChip(label: String, code: String, current: String, onSelect: (String) -> Unit) {
    FilterChip(current == code, { onSelect(code) }, { Text(label) })
}

@Composable
private fun GreetingLangSlot(
    ctx: Context, scope: kotlinx.coroutines.CoroutineScope,
    title: String, slot: String,
    source: Int, onSource: (Int) -> Unit,
    file: String, onFile: (String) -> Unit,
    text: String, onText: (String) -> Unit,
    lang: String, onLang: (String) -> Unit,
    holdFile: String? = null, onHoldFile: ((String) -> Unit)? = null,
    slotPrefix: String = "screen"
) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    var src by remember(slot) { mutableStateOf(source) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(src == 0, { src = 0; onSource(0) }, { Text("Синтез (TTS)") })
        FilterChip(src == 1, { src = 1; onSource(1) }, { Text("Свой файл") })
    }
    if (src == 0) {
        var gLang by remember(slot) { mutableStateOf(lang) }
        Text("Язык голоса TTS (явно, независимо от того, в какой это коробке):",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LangChip("CS", "cs", gLang) { gLang = it; onLang(it) }
            LangChip("RU", "ru", gLang) { gLang = it; onLang(it) }
            LangChip("EN", "en", gLang) { gLang = it; onLang(it) }
        }
        var gText by remember(slot) { mutableStateOf(text) }
        OutlinedTextField(gText, { gText = it; onText(it) },
            label = { Text("Текст приветствия ($title)") }, modifier = Modifier.fillMaxWidth())
    } else {
        var gFile by remember(slot) { mutableStateOf(file) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) scope.launch {
                val p = withContext(Dispatchers.IO) { importGreetingFile(ctx, uri, "${slotPrefix}_greeting_$slot") }
                if (p != null) { onFile(p); gFile = p }
            }
        }
        Button(onClick = { picker.launch("audio/*") }) { Text("Выбрать аудиофайл") }
        Text(if (gFile.isNotBlank()) "Файл: ${java.io.File(gFile).name}" else "Файл не выбран",
            style = MaterialTheme.typography.bodySmall)
    }
    // Hold-файл («по кругу, пока абонент ждёт») — только у скрининга, не у voicemail-фазы
    // (та проигрывается один раз, дальше сразу идёт запись — нечему тут крутиться по кругу).
    if (holdFile != null && onHoldFile != null) {
        Spacer(Modifier.height(6.dp))
        Text("После приветствия (по кругу, пока абонент ждёт) — необязательно:",
            style = MaterialTheme.typography.bodySmall)
        var gHold by remember(slot) { mutableStateOf(holdFile) }
        val holdPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) scope.launch {
                val p = withContext(Dispatchers.IO) { importGreetingFile(ctx, uri, "${slotPrefix}_hold_$slot") }
                if (p != null) { onHoldFile(p); gHold = p }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { holdPicker.launch("audio/*") }) { Text("Выбрать музыку/сообщение") }
            if (gHold.isNotBlank()) {
                TextButton(onClick = { onHoldFile(""); gHold = "" }) { Text("Убрать") }
            }
        }
        Text(if (gHold.isNotBlank()) "Файл: ${java.io.File(gHold).name} (по кругу)" else "Не задано — играет обычный зуммер",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f)
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge)
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

private fun sectionIcon(title: String): ImageVector = when {
    title.startsWith("Версия") -> Icons.Outlined.Info
    title == "Основное" -> Icons.Outlined.Settings
    title.contains("Уведомления") -> Icons.Outlined.Notifications
    title.contains("расписание") -> Icons.Outlined.Schedule
    title.contains("SMS") -> Icons.Outlined.Sms
    title.contains("Сводка") -> Icons.Outlined.Article
    title.contains("Тихий") -> Icons.Outlined.AccessTime
    title.contains("SIM") -> Icons.Outlined.SimCard
    title.contains("Избранные") -> Icons.Outlined.Star
    title.contains("CRM") -> Icons.Outlined.Cloud
    title.contains("Лимиты") -> Icons.Outlined.Tune
    title.contains("Шаблоны") -> Icons.Outlined.Article
    title.contains("LLM") -> Icons.Outlined.SmartToy
    title.contains("О компании") -> Icons.Outlined.Info
    title.contains("Прайс") -> Icons.Outlined.Article
    title.contains("Праздники") -> Icons.Outlined.Event
    title.contains("бэкап") -> Icons.Outlined.Backup
    title.contains("Разрешения") -> Icons.Outlined.Security
    title.contains("Списки") -> Icons.Outlined.Apps
    title.contains("Импорт") -> Icons.Outlined.ImportExport
    title.contains("Журнал") -> Icons.Outlined.Article
    else -> Icons.Outlined.Settings
}

/** Человеческий текст результата проверки обновления (ошибку не выдаём за «актуально»). */
private fun updLabel(res: com.davnozdu.autoresponder.update.UpdateCheck): String {
    val cur = com.davnozdu.autoresponder.update.Updater.currentVersion
    return when (res) {
        is com.davnozdu.autoresponder.update.UpdateCheck.Available ->
            "Доступна ${res.info.version} (установлена $cur)"
        is com.davnozdu.autoresponder.update.UpdateCheck.UpToDate ->
            "Установлена последняя версия ✓ ($cur, в релизах ${res.latest})"
        is com.davnozdu.autoresponder.update.UpdateCheck.Failed ->
            "Не удалось проверить: ${res.reason}"
    }
}

/** Показывает, в каком виде номер ляжет в список: с «+» и без разделителей. */
@Composable
private fun CanonicalHint(raw: String) {
    val canon = com.davnozdu.autoresponder.rules.PhoneMask.canonical(raw)
    if (canon != raw.trim()) Text("Будет сохранено: $canon",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary)
}

private fun fmtMin(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

private fun pickTime(ctx: Context, minutes: Int, onSet: (Int) -> Unit) {
    val h = minutes / 60; val m = minutes % 60
    android.app.TimePickerDialog(ctx, { _, hh, mm -> onSet(hh * 60 + mm) }, h, m, true).show()
}
