@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.plate

import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.plate.data.SignsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        val local = FoodRepository.loadLocal(this)
        val signsViewModel = ViewModelProvider(this)[SignsViewModel::class.java]
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { PlateApp(store, local, signsViewModel) }
            }
        }
    }
}

private fun Double.fmt(): String = (kotlin.math.round(this * 10) / 10).toString()

private fun csvCell(value: Any?): String {
    var text = value?.toString() ?: ""
    val formulaLeading = text.trimStart().firstOrNull()?.let { it == '=' || it == '+' || it == '-' || it == '@' } == true
    if (value is String && formulaLeading) {
        text = "'$text"
    }
    return "\"${text.replace("\"", "\"\"")}\""
}

private fun buildCsv(profile: Profile?, conditions: Set<Condition>, foods: List<Food>): String {
    val header = listOf(
        "date", "food", "serving", "kcal", "protein_g", "carbs_g", "fat_g", "fibre_g",
        "iron_mg", "calcium_mg", "vitaminA_ug", "vitaminC_mg", "potassium_mg", "sodium_mg",
        "sugars_g", "sex", "age", "weight_kg", "height_cm", "bmi", "conditions",
    )
    val date = java.time.LocalDate.now().toString()
    val rows = foods.map { food ->
        listOf<Any?>(
            date, food.name, food.serving, food.kcal, food.protein, food.carbs, food.fat, food.fibre,
            food.ironMg, food.calciumMg, food.vitaminAUg, food.vitaminCMg, food.potassiumMg,
            food.sodiumMg, food.sugarsG,
            profile?.let { if (it.male) "male" else "female" },
            profile?.age, profile?.weightKg, profile?.heightCm,
            profile?.let { (Nutrition.bmi(it) * 10).roundToInt() / 10.0 },
            conditions.joinToString("; ") { it.label },
        )
    }
    return (listOf(header) + rows).joinToString("\r\n") { row ->
        row.joinToString(",") { csvCell(it) }
    }
}

@Composable
fun PlateApp(store: Store, local: List<Food>, signsViewModel: SignsViewModel) {
    var profile by remember { mutableStateOf(store.profile) }
    var conds by remember { mutableStateOf(store.conditions) }
    val log = remember { mutableStateListOf<Food>().apply { addAll(store.log) } }
    var goal by remember { mutableStateOf(store.profile?.let { Nutrition.energyNeed(it) } ?: 2000) }
    var query by remember { mutableStateOf("") }
    var online by remember { mutableStateOf<List<Food>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var uploadConsent by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri != null) {
            exportMessage = try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw java.io.IOException("Could not open the selected file.")
                output.bufferedWriter().use { it.write(buildCsv(profile, conds, log.toList())) }
                "Data exported."
            } catch (e: java.io.IOException) {
                "Export failed: ${e.message ?: "try another folder."}"
            }
        }
    }

    fun persist() = store.save(profile, conds, log.toList())

    val words = query.lowercase().split(" ").filter { it.isNotBlank() }
    val results = if (words.isEmpty()) emptyList()
    else local.filter { f -> words.all { f.name.lowercase().contains(it) } }.take(6)
    val totals = Nutrition.totals(log)

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Plate", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 24.dp)) }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${totals.kcal.roundToInt()} kcal eaten", style = MaterialTheme.typography.headlineMedium)
                    Text("Goal $goal kcal. Protein ${totals.protein.fmt()} g, carbs ${totals.carbs.fmt()} g, fat ${totals.fat.fmt()} g.")
                }
            }
        }

        item { ProfileCard(profile) { p -> profile = p; goal = Nutrition.energyNeed(p); persist() } }

        item {
            HealthConditionsCard(conds) { condition ->
                conds = if (condition in conds) conds - condition else conds + condition
                persist()
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Search foods", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = query, onValueChange = { query = it; online = emptyList() },
                    label = { Text("e.g. ugali, salmon, yogurt") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        items(results) { f -> FoodRow(f, conds, "Add") { log.add(f); persist() } }
        if (query.isNotBlank()) {
            item {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true; error = null
                            try {
                                online = withContext(Dispatchers.IO) { OpenFoodFacts.search(query) }
                            } catch (e: Exception) {
                                error = "Could not reach Open Food Facts. Check your connection."
                            }
                            busy = false
                        }
                    },
                ) { Text(if (busy) "Searching…" else "Search online (Open Food Facts)") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            items(online) { f -> FoodRow(f, conds, "Add") { log.add(f); persist() } }
        }

        item { Text("Today's log", style = MaterialTheme.typography.titleMedium) }
        if (log.isEmpty()) item { Text("Nothing logged yet. Search for a food and tap Add.") }
        itemsIndexed(log) { i, f -> FoodRow(f, conds, "Remove") { log.removeAt(i); persist() } }
        item { TextButton(onClick = { log.clear(); persist() }) { Text("Clear today's log") } }
        item {
            Button(
                enabled = log.isNotEmpty(),
                onClick = { exportLauncher.launch("plate-${java.time.LocalDate.now()}.csv") },
            ) {
                Text("Export data")
            }
            exportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }

        item { ClinicalSignsCard(signsViewModel) }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Share today's data", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "With your permission, send your profile, selected health conditions, today's food log, nutrient totals and guideline comparisons to the app owner's Supabase database. The app will not upload until you tap Submit.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uploadConsent, onCheckedChange = {
                            uploadConsent = it
                            uploadMessage = null
                        })
                        Text("I agree to send this information.")
                    }
                    Button(
                        enabled = uploadConsent && !uploading && log.isNotEmpty() && SupabaseCollector.isConfigured,
                        onClick = {
                            scope.launch {
                                uploading = true
                                uploadMessage = null
                                try {
                                    withContext(Dispatchers.IO) {
                                        SupabaseCollector.submit(profile, goal, conds, log.toList())
                                    }
                                    uploadMessage = "Today's data was submitted."
                                } catch (e: java.io.IOException) {
                                    uploadMessage = e.message ?: "Upload failed. Check your connection."
                                } catch (e: IllegalArgumentException) {
                                    uploadMessage = e.message ?: "Check the Supabase URL configuration."
                                } finally {
                                    uploading = false
                                }
                            }
                        },
                    ) {
                        Text(
                            when {
                                uploading -> "Submitting…"
                                !SupabaseCollector.isConfigured -> "Supabase not configured"
                                else -> "Submit today's data"
                            }
                        )
                    }
                    uploadMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (!SupabaseCollector.isConfigured) {
                        Text(
                            "Add SUPABASE_ANON_KEY to local.properties or GitHub Actions secrets to enable uploads.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        item { Text("Today vs guidelines", style = MaterialTheme.typography.titleMedium) }
        val p = profile
        if (p == null) {
            item { Text("Save your profile above to compare today's food with RDA-based targets.") }
        } else {
            val flagged = log.count { Nutrition.flags(it, conds).isNotEmpty() }
            if (conds.isNotEmpty() && log.isNotEmpty()) item { Text("$flagged of ${log.size} logged foods flagged.") }
            val micronutrients = setOf("Iron", "Calcium", "Vitamin A", "Vitamin C", "Potassium", "Sodium")
            val (micros, macros) = Nutrition.targets(p, goal, conds, totals)
                .partition { it.label in micronutrients }
            item { Text("Energy and macronutrients", style = MaterialTheme.typography.titleSmall) }
            items(macros) { t -> TargetRow(t) }
            item { Text("Micronutrients", style = MaterialTheme.typography.titleSmall) }
            items(micros) { t -> TargetRow(t) }
        }
        item {
            Text(
                "Values are approximate. Targets are for healthy adults 19–50 who are not pregnant or breastfeeding. Not medical advice.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 32.dp),
            )
        }
    }
}

@Composable
private fun HealthConditionsCard(
    conditions: Set<Condition>,
    onToggle: (Condition) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var articleCondition by remember { mutableStateOf<Condition?>(null) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Health conditions", style = MaterialTheme.typography.titleMedium)
            Text(
                "Search this non-exhaustive list and choose any conditions that apply. Only conditions marked with food guidance affect this app's alerts and targets. Your care team's advice comes first.",
                style = MaterialTheme.typography.bodySmall,
            )
            DisorderDropdown(
                label = "Search health conditions",
                multiSelect = true,
                selectedConditions = conditions,
                onSelect = { condition ->
                    articleCondition = condition
                    onToggle(condition)
                },
            )
            Text("${conditions.size} condition(s) selected", style = MaterialTheme.typography.bodySmall)
            if (conditions.isNotEmpty()) {
                Text(
                    conditions.sortedBy { it.label }.joinToString { it.label },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            articleCondition?.let { condition ->
                TextButton(onClick = { uriHandler.openUri(condition.wikipediaUrl) }) {
                    Text("Read about ${condition.label} on Wikipedia")
                }
            }
            Text(
                "The catalog is informational. Conditions marked “Reference only” do not have a disease-specific food rule in this app.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DisorderDropdown(
    label: String,
    multiSelect: Boolean,
    selectedConditions: Set<Condition> = emptySet(),
    onSelect: (Condition) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val matches = Condition.values()
        .filter { it.label.contains(search.trim(), ignoreCase = true) }
        .sortedBy { it.label }

    Column {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it; expanded = true },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Close disorder list" else "Browse disorders")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            matches.forEach { condition ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (multiSelect) {
                                Checkbox(
                                    checked = condition in selectedConditions,
                                    onCheckedChange = null,
                                )
                            }
                            Column {
                                Text(condition.label)
                                Text(
                                    if (condition.hasNutritionRules) "Food guidance enabled"
                                    else "Reference only",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    },
                    onClick = {
                        onSelect(condition)
                        if (!multiSelect) {
                            search = ""
                            expanded = false
                        }
                    },
                )
            }
            if (matches.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No matching disorders") },
                    onClick = { expanded = false },
                )
            }
        }
    }
}

@Composable
private fun ClinicalSignsCard(viewModel: SignsViewModel) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val pickedIds by viewModel.pickedIds.collectAsState()
    val pickedSigns by viewModel.pickedSigns.collectAsState()
    val likelyDeficiencies by viewModel.likelyDeficiencies.collectAsState()
    val history by viewModel.history.collectAsState()
    val uriHandler = LocalUriHandler.current
    var selectedDisorder by remember { mutableStateOf<Condition?>(null) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Clinical signs (15 body areas)", style = MaterialTheme.typography.titleMedium)
            Text("Browse a disorder reference", style = MaterialTheme.typography.titleSmall)
            DisorderDropdown(
                label = "Search disorders",
                multiSelect = false,
                onSelect = { selectedDisorder = it },
            )
            selectedDisorder?.let { condition ->
                Text(
                    "${condition.label}: encyclopedia information only; this selection is not matched to signs or used to infer a diagnosis.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { uriHandler.openUri(condition.wikipediaUrl) }) {
                    Text("Open ${condition.label} on Wikipedia")
                }
            }
            Text(
                "Search signs or nutrient names, then select signs for a local assessment. These signs can have many causes and do not diagnose a deficiency. Seek assessment from a qualified health professional.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                label = { Text("Search signs or nutrient names") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (results.isEmpty()) {
                Text("No matching signs in the included dataset.", style = MaterialTheme.typography.bodySmall)
            } else {
                results.forEach { result ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = result.sign.id in pickedIds,
                            onCheckedChange = { viewModel.toggle(result.sign.id) },
                        )
                        Column {
                            Text(result.sign.sign)
                            Text(
                                result.areaName,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            if (pickedSigns.isNotEmpty()) {
                Text(
                    "${pickedSigns.size} sign(s) selected for this assessment.",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (likelyDeficiencies.isNotEmpty()) {
                    Text(
                        "Possible associations (not a diagnosis):",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    likelyDeficiencies.forEach { match ->
                        Text(
                            "${match.deficiency.name} — associated with ${match.matches} selected sign(s)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Button(onClick = { viewModel.submit() }) {
                    Text("Save assessment on this device")
                }
            }
            if (history.isNotEmpty()) {
                Text(
                    "${history.size} assessment(s) saved on this device.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun ProfileCard(profile: Profile?, onSave: (Profile) -> Unit) {
    var male by remember { mutableStateOf(profile?.male ?: true) }
    var age by remember { mutableStateOf(profile?.age?.toString() ?: "") }
    var wt by remember { mutableStateOf(profile?.weightKg?.toString() ?: "") }
    var ht by remember { mutableStateOf(profile?.heightCm?.toString() ?: "") }
    var act by remember { mutableStateOf(profile?.activity ?: 1.2) }
    var message by remember { mutableStateOf<String?>(null) }
    val levels = listOf(1.2 to "Mostly sitting", 1.375 to "Light activity", 1.55 to "Moderate activity", 1.725 to "Heavy activity")

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your profile", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = male, onClick = { male = true }, label = { Text("Male") })
                FilterChip(selected = !male, onClick = { male = false }, label = { Text("Female") })
            }
            NumberField("Age", age) { age = it }
            NumberField("Weight (kg)", wt) { wt = it }
            NumberField("Height (cm)", ht) { ht = it }
            levels.forEach { (value, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = act == value, onClick = { act = value })
                    Text(label)
                }
            }
            Button(onClick = {
                val a = age.toIntOrNull(); val w = wt.toDoubleOrNull(); val h = ht.toDoubleOrNull()
                if (a == null || w == null || h == null || a !in 19..100 || w !in 20.0..300.0 || h !in 100.0..230.0) {
                    message = "Enter an age of 19 or over, weight in kg (20–300) and height in cm (100–230)."
                } else {
                    message = null
                    onSave(Profile(male, a, w, h, act))
                }
            }) { Text("Save profile and calculate") }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (profile != null) {
                val b = Nutrition.bmi(profile)
                val (lo, hi) = Nutrition.healthyRangeKg(profile)
                Text("BMI ${b.fmt()}: ${Nutrition.category(b)}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Healthy range for your height: ${lo.fmt()}–${hi.fmt()} kg. Estimated daily energy need: ${Nutrition.energyNeed(profile)} kcal. BMI is a screening number and ignores muscle, age and body shape.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            ChildGrowthCard()
        }
    }
}

@Composable
private fun ChildGrowthCard() {
    val context = LocalContext.current
    val calculator = remember(context) { ChildGrowthCalculator(context.applicationContext) }
    var male by remember { mutableStateOf(true) }
    var age by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var measuredAsLength by remember { mutableStateOf(true) }
    var scores by remember { mutableStateOf<ChildGrowthScores?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Child growth Z-scores (under 5)", style = MaterialTheme.typography.titleMedium)
        Text(
            "WHO references for weight-for-length/height (W/H), height-for-age (H/A) and weight-for-age (W/A).",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = male,
                onClick = { male = true; scores = null; message = null },
                label = { Text("Boy") },
            )
            FilterChip(
                selected = !male,
                onClick = { male = false; scores = null; message = null },
                label = { Text("Girl") },
            )
        }
        NumberField("Age (months, 0 to under 60)", age) { age = it; scores = null; message = null }
        NumberField("Weight (kg)", weight) { weight = it; scores = null; message = null }
        NumberField("Length / height (cm)", height) { height = it; scores = null; message = null }
        Text("How was the child measured?", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = measuredAsLength,
                onClick = { measuredAsLength = true; scores = null; message = null },
                label = { Text("Lying down") },
            )
            FilterChip(
                selected = !measuredAsLength,
                onClick = { measuredAsLength = false; scores = null; message = null },
                label = { Text("Standing") },
            )
        }
        Text(
            "Age in months is converted to WHO reference days (30.4375 days per month, rounded to the nearest day). If age is known in days, divide by 30.4375 before entering. WHO applies a 0.7 cm adjustment when measurement position differs from the child's age-based standard.",
            style = MaterialTheme.typography.bodySmall,
        )
        Button(onClick = {
            val ageValue = age.toDoubleOrNull()
            val weightValue = weight.toDoubleOrNull()
            val heightValue = height.toDoubleOrNull()
            if (ageValue == null || weightValue == null || heightValue == null ||
                !ageValue.isFinite() || ageValue !in 0.0..<60.0 ||
                !weightValue.isFinite() || weightValue <= 0.0 ||
                !heightValue.isFinite() || heightValue <= 0.0
            ) {
                scores = null
                message = "Enter an age from 0 to under 60 months and positive weight and length/height."
            } else {
                scores = calculator.calculate(male, ageValue, weightValue, heightValue, measuredAsLength)
                message = if (scores == null) "No WHO reference value is available for this age." else null
            }
        }) {
            Text("Calculate Z-scores")
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        scores?.let {
            Text("W/H: ${it.weightForHeight?.let(::scoreText) ?: "Outside WHO measurement range"}")
            Text("H/A: ${scoreText(it.heightForAge)}")
            Text("W/A: ${scoreText(it.weightForAge)}")
        }
        Text(
            "WHO Child Growth Standards (2006). These reference scores are for screening and are not a diagnosis.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun scoreText(score: Double): String = String.format(java.util.Locale.US, "%.2f", score)

@Composable
fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun FoodRow(food: Food, conds: Set<Condition>, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(food.name)
            Text(
                "${food.serving}: ${food.kcal.roundToInt()} kcal, P ${food.protein.fmt()}, C ${food.carbs.fmt()}, F ${food.fat.fmt()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Nutrition.flags(food, conds).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
fun TargetRow(t: Target) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${t.label}: ${t.value.roundToInt()} ${t.unit}")
            Text(
                if (t.hi != null) "${t.lo.roundToInt()}–${t.hi.roundToInt()} ${t.unit}" else "at least ${t.lo.roundToInt()} ${t.unit}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        LinearProgressIndicator(progress = { t.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        Text("${t.status}. ${t.note}", style = MaterialTheme.typography.bodySmall)
    }
}
