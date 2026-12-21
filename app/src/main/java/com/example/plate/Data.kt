package com.example.plate

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.URI
import java.time.LocalDate

/** One serving of a food. Micronutrients are per serving. */
data class Food(
    val name: String,
    val serving: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fibre: Double = 0.0,
    val ironMg: Double = 0.0,
    val calciumMg: Double = 0.0,
    val vitaminAUg: Double = 0.0,
    val vitaminCMg: Double = 0.0,
    val potassiumMg: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val sugarsG: Double = 0.0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name); put("serving", serving); put("kcal", kcal)
        put("protein", protein); put("carbs", carbs); put("fat", fat)
        put("fibre", fibre); put("ironMg", ironMg); put("calciumMg", calciumMg)
        put("vitaminAUg", vitaminAUg); put("vitaminCMg", vitaminCMg)
        put("potassiumMg", potassiumMg); put("sodiumMg", sodiumMg); put("sugarsG", sugarsG)
    }

    companion object {
        fun fromJson(o: JSONObject) = Food(
            o.getString("name"), o.optString("serving", ""),
            o.optDouble("kcal", 0.0), o.optDouble("protein", 0.0),
            o.optDouble("carbs", 0.0), o.optDouble("fat", 0.0),
            o.optDouble("fibre", 0.0), o.optDouble("ironMg", 0.0),
            o.optDouble("calciumMg", 0.0), o.optDouble("vitaminAUg", 0.0),
            o.optDouble("vitaminCMg", 0.0), o.optDouble("potassiumMg", 0.0),
            o.optDouble("sodiumMg", 0.0), o.optDouble("sugarsG", 0.0),
        )
    }
}

enum class Condition(
    val label: String,
    val wikipediaTitle: String = label,
    val hasNutritionRules: Boolean = false,
) {
    DIABETES("Type 2 diabetes or prediabetes", "Type 2 diabetes", true),
    HYPERTENSION("High blood pressure", "Hypertension", true),
    HEART("High cholesterol or heart disease", "Cardiovascular disease", true),
    KIDNEY("Chronic kidney disease", "Chronic kidney disease", true),
    ANAEMIA("Iron-deficiency anaemia", "Iron-deficiency anemia", true),
    OSTEOPOROSIS("Osteoporosis", "Osteoporosis", true),
    OBESITY("Overweight or obesity", "Obesity", true),
    ASTHMA("Asthma"),
    CANCER("Cancer"),
    CELIAC("Coeliac disease", "Celiac disease"),
    CIRRHOSIS("Liver cirrhosis", "Cirrhosis"),
    COPD("Chronic obstructive pulmonary disease"),
    CROHNS("Crohn's disease"),
    DEPRESSION("Depression"),
    DIARRHEA("Chronic diarrhoea", "Diarrhea"),
    DIVERTICULAR_DISEASE("Diverticular disease"),
    EPILEPSY("Epilepsy"),
    FOOD_ALLERGY("Food allergy"),
    GALLSTONES("Gallstones", "Gallstone"),
    GERD("Gastro-oesophageal reflux disease", "Gastroesophageal reflux disease"),
    GOUT("Gout"),
    HEART_FAILURE("Heart failure"),
    HIV("HIV/AIDS", "HIV/AIDS"),
    HYPERTHYROIDISM("Hyperthyroidism"),
    HYPOTHYROIDISM("Hypothyroidism"),
    INFLAMMATORY_BOWEL_DISEASE("Inflammatory bowel disease"),
    IRRITABLE_BOWEL_SYNDROME("Irritable bowel syndrome"),
    LACTOSE_INTOLERANCE("Lactose intolerance"),
    LUPUS("Systemic lupus erythematosus", "Systemic lupus erythematosus"),
    MIGRAINE("Migraine"),
    MULTIPLE_SCLEROSIS("Multiple sclerosis"),
    PANCREATITIS("Chronic pancreatitis"),
    PARKINSONS("Parkinson's disease", "Parkinson's disease"),
    PEPTIC_ULCER("Peptic ulcer disease"),
    PREGNANCY("Pregnancy"),
    RHEUMATOID_ARTHRITIS("Rheumatoid arthritis"),
    SICKLE_CELL_DISEASE("Sickle cell disease"),
    SLEEP_APNEA("Sleep apnoea", "Sleep apnea"),
    STROKE("Stroke"),
    THALASSEMIA("Thalassaemia", "Thalassemia"),
    TUBERCULOSIS("Tuberculosis"),
    ULCERATIVE_COLITIS("Ulcerative colitis"),
    URINARY_STONES("Kidney stones", "Kidney stone"),
    VITAMIN_DEFICIENCY("Vitamin deficiency"),
    ;

    val wikipediaUrl: String
        get() = "https://en.wikipedia.org/wiki/${Uri.encode(wikipediaTitle.replace(' ', '_'))}"
}

data class Profile(
    val male: Boolean,
    val age: Int,
    val weightKg: Double,
    val heightCm: Double,
    val activity: Double,
)

/** Built-in foods (common and Kenyan), shipped as assets/foods.json. */
object FoodRepository {
    fun loadLocal(ctx: Context): List<Food> {
        val text = ctx.assets.open("foods.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        return List(arr.length()) { Food.fromJson(arr.getJSONObject(it)) }
    }
}

/**
 * Online search against Open Food Facts (packaged foods, includes barcodes).
 * Values are per 100 g. Call from a background thread.
 */
object OpenFoodFacts {
    fun search(query: String): List<Food> {
        val terms = query.trim()
        if (terms.isEmpty()) return emptyList()
        val q = URLEncoder.encode(terms, "UTF-8")
        val url = URL(
            "https://world.openfoodfacts.org/cgi/search.pl?search_terms=$q" +
                "&search_simple=1&action=process&json=1&page_size=10&fields=product_name,nutriments"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "Plate/0.1 (Android nutrition tracker)")
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            throw java.io.IOException("Open Food Facts returned HTTP ${conn.responseCode}")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val products = JSONObject(text).optJSONArray("products") ?: return emptyList()
        val out = mutableListOf<Food>()
        for (i in 0 until products.length()) {
            val p = products.getJSONObject(i)
            val n = p.optJSONObject("nutriments") ?: continue
            val name = p.optString("product_name").trim()
            if (name.isEmpty()) continue
            fun v(key: String): Double = n.optDouble(key, 0.0).let { if (it.isNaN()) 0.0 else it }
            out += Food(
                name = name, serving = "100 g",
                kcal = v("energy-kcal_100g"), protein = v("proteins_100g"),
                carbs = v("carbohydrates_100g"), fat = v("fat_100g"),
                fibre = v("fiber_100g"),
                ironMg = v("iron_100g") * 1000, calciumMg = v("calcium_100g") * 1000,
                vitaminAUg = v("vitamin-a_100g") * 1_000_000, vitaminCMg = v("vitamin-c_100g") * 1000,
                potassiumMg = v("potassium_100g") * 1000, sodiumMg = v("sodium_100g") * 1000,
                sugarsG = v("sugars_100g"),
            )
        }
        return out
    }
}

/** Sends an explicitly submitted daily log to the owner's Supabase table. */
object SupabaseCollector {
    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    fun submit(profile: Profile?, goalKcal: Int, conditions: Set<Condition>, items: List<Food>) {
        check(isConfigured) { "Supabase is not configured for this build." }
        val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val uri = URI.create(base)
        require(uri.scheme.equals("https", ignoreCase = true) && uri.host != null &&
            uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Supabase URL must be a valid HTTPS project URL."
        }

        val totals = Nutrition.totals(items)
        val profileJson = profile?.let { p ->
            val bmi = Nutrition.bmi(p)
            val (healthyMinKg, healthyMaxKg) = Nutrition.healthyRangeKg(p)
            JSONObject().apply {
                put("sex", if (p.male) "Male" else "Female")
                put("age", p.age)
                put("weight_kg", p.weightKg)
                put("height_cm", p.heightCm)
                put("activity_factor", p.activity)
                put(
                    "activity_level",
                    when (p.activity) {
                        1.2 -> "Mostly sitting"
                        1.375 -> "Light activity"
                        1.55 -> "Moderate activity"
                        1.725 -> "Heavy activity"
                        else -> "Other"
                    },
                )
                put("bmi", bmi)
                put("bmi_category", Nutrition.category(bmi))
                put("healthy_weight_min_kg", healthyMinKg)
                put("healthy_weight_max_kg", healthyMaxKg)
                put("estimated_energy_need_kcal", Nutrition.energyNeed(p))
            }
        } ?: JSONObject.NULL

        val dailyTotals = JSONObject().apply {
            put("goal_kcal", goalKcal)
            put("kcal", totals.kcal)
            put("protein_g", totals.protein)
            put("carbs_g", totals.carbs)
            put("fat_g", totals.fat)
            put("fibre_g", totals.fibre)
            put("iron_mg", totals.iron)
            put("calcium_mg", totals.calcium)
            put("vitamin_a_ug", totals.vitaminA)
            put("vitamin_c_mg", totals.vitaminC)
            put("potassium_mg", totals.potassium)
            put("sodium_mg", totals.sodium)
            put("sugars_g", totals.sugars)
        }
        val targets = JSONArray().apply {
            profile?.let { p ->
                Nutrition.targets(p, goalKcal, conditions, totals).forEach { target ->
                    put(JSONObject().apply {
                        put("label", target.label)
                        put("value", target.value)
                        put("minimum", target.lo)
                        put("maximum", target.hi ?: JSONObject.NULL)
                        put("unit", target.unit)
                        put("status", target.status)
                        put("progress", target.progress.toDouble())
                        put("note", target.note)
                    })
                }
            }
        }

        val payload = JSONObject().apply {
            put("consent", true)
            put("age", profile?.age ?: JSONObject.NULL)
            put("conditions", JSONArray(conditions.map { it.label }))
            put("profile", profileJson)
            put("daily_totals", dailyTotals)
            put("targets", targets)
            put("food_log", JSONArray().apply { items.forEach { put(it.toJson()) } })
        }
        val connection = URL("$base/rest/v1/app_submissions").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Prefer", "return=minimal")
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload.toString()) }
            if (connection.responseCode !in 200..299) {
                throw java.io.IOException(
                    "Supabase rejected the upload (HTTP ${connection.responseCode}). Check the table and insert policy."
                )
            }
        } finally {
            connection.disconnect()
        }
    }
}

/** Saves profile, conditions and today's log on the device. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("plate", Context.MODE_PRIVATE)
    private val today get() = LocalDate.now().toString()

    val profile: Profile?
        get() = sp.getString("profile", null)?.let { s ->
            val o = JSONObject(s)
            Profile(o.getBoolean("male"), o.getInt("age"), o.getDouble("w"), o.getDouble("h"), o.getDouble("act"))
        }

    val conditions: Set<Condition>
        get() = (sp.getStringSet("conds", emptySet()) ?: emptySet())
            .mapNotNull { runCatching { Condition.valueOf(it) }.getOrNull() }.toSet()

    val log: List<Food>
        get() {
            if (sp.getString("log_date", null) != today) return emptyList()
            return sp.getString("log", null)?.let { s ->
                val a = JSONArray(s)
                List(a.length()) { Food.fromJson(a.getJSONObject(it)) }
            } ?: emptyList()
        }

    fun save(p: Profile?, c: Set<Condition>, items: List<Food>) {
        val editor = sp.edit()
        if (p != null) {
            editor.putString(
                "profile",
                JSONObject().put("male", p.male).put("age", p.age).put("w", p.weightKg)
                    .put("h", p.heightCm).put("act", p.activity).toString()
            )
        }
        editor.putStringSet("conds", c.map { it.name }.toSet())
        editor.putString("log_date", today)
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        editor.putString("log", arr.toString())
        editor.apply()
    }
}
