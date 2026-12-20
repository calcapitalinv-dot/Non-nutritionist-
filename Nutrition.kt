package com.example.plate

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class Totals(
    val kcal: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0,
    val fibre: Double = 0.0, val iron: Double = 0.0, val calcium: Double = 0.0,
    val vitaminA: Double = 0.0, val vitaminC: Double = 0.0, val potassium: Double = 0.0,
    val sodium: Double = 0.0, val sugars: Double = 0.0,
)

/** A daily target. [hi] is null for "at least [lo]" targets. */
data class Target(
    val label: String, val value: Double, val lo: Double, val hi: Double?,
    val unit: String, val note: String,
) {
    val status: String
        get() = when {
            value == 0.0 -> "Nothing logged yet"
            value < lo -> "Below target"
            hi != null && value > hi -> "Above range"
            hi != null -> "In range"
            else -> "Meets target"
        }
    val progress: Float get() = ((value / (hi ?: lo)).coerceIn(0.0, 1.0)).toFloat()
}

object Nutrition {
    fun bmi(p: Profile): Double = p.weightKg / (p.heightCm / 100.0).pow(2)

    fun category(bmi: Double): String = when {
        bmi < 18.5 -> "Underweight"
        bmi < 25.0 -> "Healthy weight"
        bmi < 30.0 -> "Overweight"
        else -> "Obesity range"
    }

    fun healthyRangeKg(p: Profile): Pair<Double, Double> {
        val m = p.heightCm / 100.0
        return 18.5 * m * m to 24.9 * m * m
    }

    /** Mifflin-St Jeor estimate times activity factor. */
    fun energyNeed(p: Profile): Int {
        val bmr = 10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.male) 5 else -161
        return (bmr * p.activity).roundToInt()
    }

    fun totals(items: List<Food>) = Totals(
        kcal = items.sumOf { it.kcal }, protein = items.sumOf { it.protein },
        carbs = items.sumOf { it.carbs }, fat = items.sumOf { it.fat },
        fibre = items.sumOf { it.fibre }, iron = items.sumOf { it.ironMg },
        calcium = items.sumOf { it.calciumMg }, vitaminA = items.sumOf { it.vitaminAUg },
        vitaminC = items.sumOf { it.vitaminCMg }, potassium = items.sumOf { it.potassiumMg },
        sodium = items.sumOf { it.sodiumMg }, sugars = items.sumOf { it.sugarsG },
    )

    private val unsaturated = setOf(
        "Olive oil", "Avocado", "Almonds", "Peanut butter", "Salmon, cooked", "Tofu, firm", "Hummus",
    )
    private val saturated = setOf("Butter", "Cheddar cheese", "Nyama choma (grilled goat or beef)")
    private val teaCoffee = setOf("Chai (tea with milk and sugar)", "Coffee, black")

    /** Warnings for one serving of [f], given the person's conditions. */
    fun flags(f: Food, c: Set<Condition>): List<String> {
        val o = mutableListOf<String>()
        val salty = f.sodiumMg >= 300
        if (Condition.DIABETES in c) {
            if (f.carbs >= 45) o += "Diabetes: high carbs (${f.carbs.roundToInt()} g). Keep the portion small and add vegetables or protein."
            else if (f.carbs >= 15 && f.fibre < 1) o += "Diabetes: fast sugars with little fibre. Limit or swap."
        }
        if (Condition.HYPERTENSION in c && salty) o += "Blood pressure: high in salt (${f.sodiumMg.roundToInt()} mg sodium)."
        if (Condition.HEART in c && ((f.fat >= 10 && f.name !in unsaturated) || f.name in saturated)) {
            o += "Heart: high in fat, often saturated. Keep portions small."
        }
        if (Condition.KIDNEY in c) {
            if (f.potassiumMg >= 500) o += "Kidney: high potassium (${f.potassiumMg.roundToInt()} mg)."
            if (salty && Condition.HYPERTENSION !in c) o += "Kidney: high in salt (${f.sodiumMg.roundToInt()} mg sodium)."
            if (f.name == "Cola") o += "Kidney: dark colas contain phosphorus additives."
        }
        if (Condition.ANAEMIA in c && f.name in teaCoffee) o += "Anaemia: tea and coffee reduce iron absorption. Have them between meals."
        if (Condition.OSTEOPOROSIS in c && f.name == "Cola") o += "Bones: cola adds no calcium. Swap for milk or water where you can."
        if (Condition.OBESITY in c) {
            if (f.kcal >= 250) o += "Weight: high in calories for one serving. Watch the portion."
            else if (f.carbs >= 15 && f.fibre < 1) o += "Weight: sugary with little fibre. Limit or swap."
        }
        return o
    }

    /** Daily targets from RDA/AI and WHO guidance, adjusted for conditions. */
    fun targets(p: Profile, goal: Int, c: Set<Condition>, t: Totals): List<Target> {
        val g = goal.toDouble()
        val diab = Condition.DIABETES in c
        val heart = Condition.HEART in c
        val m = p.male
        val sodiumLimit = if (Condition.HYPERTENSION in c || Condition.KIDNEY in c) 1500.0 else 2000.0
        val list = mutableListOf(
            Target("Energy", t.kcal, g * .9, g * 1.1, "kcal", "Your calorie goal, within 10%."),
            Target("Protein", t.protein, .8 * p.weightKg, null, "g", "RDA is 0.8 g per kg of body weight."),
            Target(
                "Carbs", t.carbs, max(130.0, (if (diab) .40 else .45) * g / 4), (if (diab) .50 else .65) * g / 4, "g",
                if (diab) "40–50% of energy for diabetes." else "45–65% of energy, at least 130 g.",
            ),
            Target(
                "Fat", t.fat, .2 * g / 9, (if (heart) .30 else .35) * g / 9, "g",
                if (heart) "20–30% of energy for heart health." else "20–35% of energy.",
            ),
            Target("Fibre", t.fibre, if (m) 38.0 else 25.0, null, "g", "AI for adults 19–50."),
            Target(
                "Iron", t.iron, if (Condition.ANAEMIA in c || !m) 18.0 else 8.0, null, "mg",
                if (Condition.ANAEMIA in c) "Raised for iron-deficiency anaemia. Your doctor sets your dose." else "RDA.",
            ),
            Target(
                "Calcium", t.calcium, if (Condition.OSTEOPOROSIS in c) 1200.0 else 1000.0, null, "mg",
                if (Condition.OSTEOPOROSIS in c) "Raised for bone health." else "RDA.",
            ),
            Target("Vitamin A", t.vitaminA, if (m) 900.0 else 700.0, null, "µg", "RDA, as retinol equivalents."),
            Target("Vitamin C", t.vitaminC, if (m) 90.0 else 75.0, null, "mg", "RDA."),
        )
        list += if (Condition.KIDNEY in c) {
            Target("Potassium", t.potassium, 0.0, 2000.0, "mg", "Limited for kidney disease. Your care team sets your limit.")
        } else {
            Target("Potassium", t.potassium, if (m) 3400.0 else 2600.0, null, "mg", "AI.")
        }
        list += Target("Sodium", t.sodium, 0.0, sodiumLimit, "mg", "Limit per day. WHO: under 2,000 mg, about 5 g of salt.")
        list += Target("Sugars", t.sugars, 0.0, .1 * g / 4, "g", "Guide of 10% of energy. WHO's limit is for free sugars.")
        return list
    }
}
