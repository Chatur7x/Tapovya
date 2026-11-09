package com.tapovya.app.core.data

import com.tapovya.app.core.model.Exercise
import com.tapovya.app.core.model.FoodEntry
import com.tapovya.app.core.model.TemplateBlock
import com.tapovya.app.core.model.WorkoutTemplate

/**
 * On-device reference catalogs (offline mirror of the backend seed).
 * Nutrition values are approximate reference figures (+/- 15%), shown as estimates.
 */
object Catalog {

    val foods: List<FoodEntry> = listOf(
        f("cooked_rice", "Cooked white rice", 130.0, 2.7, 28.0, 0.3, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan", "gluten"), listOf("lunch", "dinner"), "indian"),
        f("brown_rice", "Cooked brown rice", 123.0, 2.7, 25.6, 1.0, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan", "gluten", "whole_grain"), listOf("lunch", "dinner"), "global"),
        f("roti", "Whole-wheat roti", 264.0, 6.4, 49.6, 3.9, 40.0, "1 roti (40 g)", listOf("vegetarian", "vegan", "gluten"), listOf("lunch", "dinner"), "indian"),
        f("paratha_plain", "Plain paratha", 300.0, 6.0, 40.0, 12.0, 80.0, "1 paratha (80 g)", listOf("vegetarian", "gluten"), listOf("breakfast"), "indian"),
        f("toor_dal", "Cooked toor dal", 116.0, 6.3, 20.0, 2.4, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("rajma", "Rajma (kidney bean curry)", 140.0, 6.0, 22.0, 3.5, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("chole", "Chole (chickpea curry)", 150.0, 6.0, 20.0, 5.0, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("sambar", "Sambar", 55.0, 2.8, 7.0, 2.0, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan"), listOf("lunch", "dinner"), "indian"),
        f("idli", "Idli", 132.0, 3.4, 28.0, 0.4, 40.0, "1 idli (40 g)", listOf("vegetarian", "vegan", "gluten"), listOf("breakfast"), "indian"),
        f("dosa_plain", "Plain dosa", 168.0, 3.9, 29.0, 3.7, 100.0, "1 dosa (100 g)", listOf("vegetarian", "vegan", "gluten"), listOf("breakfast"), "indian"),
        f("poha", "Poha (flattened rice)", 140.0, 2.5, 27.0, 2.4, 200.0, "1 plate (200 g)", listOf("vegetarian", "vegan", "gluten"), listOf("breakfast"), "indian"),
        f("upma", "Upma", 132.0, 3.0, 22.0, 3.5, 200.0, "1 plate (200 g)", listOf("vegetarian", "gluten"), listOf("breakfast"), "indian"),
        f("khichdi", "Khichdi", 120.0, 4.0, 22.0, 2.0, 250.0, "1 bowl (250 g)", listOf("vegetarian", "vegan", "gluten"), listOf("lunch", "dinner"), "indian"),
        f("paneer_raw", "Paneer", 265.0, 18.0, 3.0, 21.0, 100.0, "1 cup cubes (100 g)", listOf("vegetarian", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("curd", "Curd / plain yogurt", 61.0, 3.5, 4.7, 3.3, 150.0, "1 bowl (150 g)", listOf("vegetarian", "milk"), listOf("lunch", "snack"), "indian"),
        f("greek_yogurt", "Greek yogurt (plain)", 97.0, 9.0, 4.0, 5.0, 150.0, "1 cup (150 g)", listOf("vegetarian", "milk", "high_protein"), listOf("breakfast", "snack"), "global"),
        f("milk_whole", "Whole milk", 61.0, 3.2, 4.8, 3.3, 200.0, "1 glass (200 ml)", listOf("vegetarian", "milk"), listOf("breakfast", "snack"), "global"),
        f("boiled_egg", "Boiled egg", 155.0, 13.0, 1.1, 11.0, 50.0, "1 egg (50 g)", listOf("eggetarian", "high_protein"), listOf("breakfast", "snack"), "global"),
        f("omelette", "Egg omelette", 154.0, 11.0, 1.0, 12.0, 120.0, "2-egg omelette (120 g)", listOf("eggetarian", "high_protein"), listOf("breakfast"), "global"),
        f("chicken_breast", "Cooked chicken breast", 165.0, 31.0, 0.0, 3.6, 150.0, "1 fillet (150 g)", listOf("high_protein"), listOf("lunch", "dinner"), "global"),
        f("fish_rohu", "Cooked fish (rohu)", 97.0, 17.0, 0.0, 3.0, 150.0, "1 fillet (150 g)", listOf("pescatarian", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("salmon", "Cooked salmon", 208.0, 20.0, 0.0, 13.0, 150.0, "1 fillet (150 g)", listOf("pescatarian", "high_protein"), listOf("lunch", "dinner"), "global"),
        f("tofu", "Tofu", 76.0, 8.0, 1.9, 4.8, 150.0, "1 block (150 g)", listOf("vegetarian", "vegan", "soy", "high_protein"), listOf("lunch", "dinner"), "global"),
        f("soya_chunks_cooked", "Cooked soya chunks", 130.0, 20.5, 13.0, 0.6, 100.0, "1 cup (100 g)", listOf("vegetarian", "vegan", "soy", "high_protein"), listOf("lunch", "dinner"), "indian"),
        f("oats_dry", "Rolled oats (dry)", 389.0, 16.9, 66.0, 6.9, 40.0, "1/2 cup (40 g)", listOf("vegetarian", "vegan", "gluten", "whole_grain"), listOf("breakfast"), "global"),
        f("wheat_bread", "Whole-wheat bread", 247.0, 13.0, 41.0, 3.4, 60.0, "2 slices (60 g)", listOf("vegetarian", "vegan", "gluten"), listOf("breakfast"), "global"),
        f("potato_boiled", "Boiled potato", 87.0, 1.9, 20.0, 0.1, 150.0, "1 potato (150 g)", listOf("vegetarian", "vegan"), listOf("lunch", "dinner"), "global"),
        f("sweet_potato", "Sweet potato", 86.0, 1.6, 20.0, 0.1, 150.0, "1 medium (150 g)", listOf("vegetarian", "vegan"), listOf("snack"), "global"),
        f("mixed_veg_curry", "Mixed vegetable curry", 95.0, 2.5, 10.0, 5.0, 200.0, "1 bowl (200 g)", listOf("vegetarian", "vegan"), listOf("lunch", "dinner"), "indian"),
        f("spinach_cooked", "Cooked spinach (palak)", 23.0, 2.4, 3.6, 0.4, 150.0, "1 bowl (150 g)", listOf("vegetarian", "vegan"), listOf("lunch", "dinner"), "indian"),
        f("sprout_salad", "Moong sprout salad", 40.0, 3.5, 6.0, 0.5, 150.0, "1 bowl (150 g)", listOf("vegetarian", "vegan", "high_protein"), listOf("snack", "breakfast"), "indian"),
        f("banana", "Banana", 89.0, 1.1, 23.0, 0.3, 120.0, "1 medium (120 g)", listOf("vegetarian", "vegan"), listOf("snack"), "global"),
        f("apple", "Apple", 52.0, 0.3, 14.0, 0.2, 180.0, "1 medium (180 g)", listOf("vegetarian", "vegan"), listOf("snack"), "global"),
        f("mango", "Mango", 60.0, 0.8, 15.0, 0.4, 200.0, "1 cup (200 g)", listOf("vegetarian", "vegan"), listOf("snack"), "indian"),
        f("orange_juice", "Orange juice (fresh)", 45.0, 0.7, 10.4, 0.2, 200.0, "1 glass (200 ml)", listOf("vegetarian", "vegan"), listOf("breakfast"), "global"),
        f("peanut_butter", "Peanut butter", 588.0, 25.0, 20.0, 50.0, 30.0, "2 tbsp (30 g)", listOf("vegetarian", "vegan", "peanuts", "high_protein"), listOf("breakfast", "snack"), "global"),
        f("almonds", "Almonds", 579.0, 21.0, 22.0, 50.0, 30.0, "1 handful (30 g)", listOf("vegetarian", "vegan", "tree_nuts"), listOf("snack"), "global"),
        f("peanuts", "Peanuts (roasted)", 567.0, 26.0, 16.0, 49.0, 30.0, "1 handful (30 g)", listOf("vegetarian", "vegan", "peanuts", "high_protein"), listOf("snack"), "global"),
        f("ghee", "Ghee", 900.0, 0.0, 0.0, 100.0, 10.0, "1 tsp (10 g)", listOf("vegetarian"), emptyList(), "indian"),
        f("honey", "Honey", 304.0, 0.3, 82.0, 0.0, 15.0, "1 tbsp (15 g)", listOf("vegetarian", "vegan", "added_sugar"), emptyList(), "global"),
        f("dark_chocolate", "Dark chocolate (70%)", 598.0, 7.8, 46.0, 43.0, 20.0, "2 squares (20 g)", listOf("vegetarian"), listOf("snack"), "global"),
        f("whey_scoop", "Whey protein (dry)", 380.0, 80.0, 10.0, 5.0, 30.0, "1 scoop (30 g)", listOf("vegetarian", "milk", "high_protein"), listOf("snack"), "global"),
        f("tea_milk", "Tea with milk & sugar", 45.0, 1.2, 7.0, 1.5, 150.0, "1 cup (150 ml)", listOf("vegetarian", "milk", "added_sugar"), listOf("snack"), "indian"),
        f("coffee_black", "Black coffee", 2.0, 0.1, 0.0, 0.0, 200.0, "1 cup (200 ml)", listOf("vegetarian", "vegan"), listOf("breakfast", "snack"), "global"),
        f("lassi_sweet", "Sweet lassi", 105.0, 2.5, 17.0, 3.0, 250.0, "1 glass (250 ml)", listOf("vegetarian", "milk", "added_sugar"), listOf("snack"), "indian"),
    )

    val exercises: List<Exercise> = listOf(
        e("back_squat", "Barbell back squat", listOf("gym"), "full_gym", listOf("quads", "glutes", "core"), 6.0, "Bar on upper traps, brace, sit between hips, knees track toes.", false),
        e("front_squat", "Front squat", listOf("gym"), "full_gym", listOf("quads", "core"), 6.0, "Elbows high, bar on front delts, upright torso.", false),
        e("deadlift", "Conventional deadlift", listOf("gym"), "full_gym", listOf("hamstrings", "glutes", "back"), 6.0, "Bar over midfoot, flat back, push the floor away.", false),
        e("romanian_deadlift", "Romanian deadlift", listOf("gym"), "full_gym", listOf("hamstrings", "glutes"), 5.5, "Soft knees, push hips back, feel the hamstring stretch.", false),
        e("bench_press", "Barbell bench press", listOf("gym"), "full_gym", listOf("chest", "triceps", "shoulders"), 5.5, "Shoulder blades pinned, bar to lower chest.", false),
        e("incline_db_press", "Incline dumbbell press", listOf("gym"), "full_gym", listOf("chest", "shoulders"), 5.0, "30-degree bench, press up and slightly in.", false),
        e("overhead_press", "Standing overhead press", listOf("gym"), "full_gym", listOf("shoulders", "triceps", "core"), 5.0, "Brace core, bar from clavicle to overhead.", false),
        e("lat_pulldown", "Lat pulldown", listOf("gym"), "full_gym", listOf("lats", "biceps"), 4.8, "Chest up, pull bar to collarbone.", false),
        e("pull_up", "Pull-up", listOf("gym", "calisthenics"), "pull_up_bar", listOf("lats", "biceps", "core"), 8.0, "Dead hang, pull chest to bar, avoid swinging.", false),
        e("chin_up", "Chin-up", listOf("gym", "calisthenics"), "pull_up_bar", listOf("lats", "biceps"), 8.0, "Supinated grip, chin clears the bar.", false),
        e("barbell_row", "Barbell row", listOf("gym"), "full_gym", listOf("back", "lats"), 5.5, "Hinge to 45 degrees, pull bar to lower ribs.", false),
        e("seated_row", "Seated cable row", listOf("gym"), "full_gym", listOf("back", "biceps"), 4.8, "Neutral spine, drive elbows back.", false),
        e("leg_press", "Leg press", listOf("gym"), "full_gym", listOf("quads", "glutes"), 5.0, "Feet shoulder-width, lower to 90 degrees.", false),
        e("leg_curl", "Leg curl", listOf("gym"), "full_gym", listOf("hamstrings"), 4.0, "Curl fully, return slowly.", false),
        e("leg_extension", "Leg extension", listOf("gym"), "full_gym", listOf("quads"), 4.0, "Extend to straight, pause, lower with control.", false),
        e("calf_raise", "Standing calf raise", listOf("gym", "home"), "bodyweight", listOf("calves"), 4.0, "Full stretch at bottom, pause at top.", false),
        e("bicep_curl", "Bicep curl", listOf("gym", "home"), "dumbbells", listOf("biceps"), 4.0, "Elbows pinned, no swinging. Camera rep counting supported.", true),
        e("hammer_curl", "Hammer curl", listOf("gym", "home"), "dumbbells", listOf("biceps", "forearms"), 4.0, "Neutral grip throughout.", false),
        e("tricep_pushdown", "Tricep pushdown", listOf("gym"), "full_gym", listOf("triceps"), 4.0, "Elbows at sides, extend fully.", false),
        e("lateral_raise", "Lateral raise", listOf("gym", "home"), "dumbbells", listOf("shoulders"), 4.0, "Raise to shoulder height, lead with elbows.", false),
        e("face_pull", "Face pull", listOf("gym"), "full_gym", listOf("rear_delts", "upper_back"), 4.0, "Pull rope to forehead, externally rotate.", false),
        e("hip_thrust", "Hip thrust", listOf("gym", "home"), "bench", listOf("glutes", "hamstrings"), 4.5, "Chin tucked, drive hips to full extension.", false),
        e("plank", "Plank", listOf("gym", "home", "calisthenics"), "mat", listOf("core"), 4.0, "Straight line ears-hips-heels, brace hard. Time-based.", false),
        e("hanging_knee_raise", "Hanging knee raise", listOf("gym", "calisthenics"), "pull_up_bar", listOf("core"), 5.0, "Knees to chest, no swinging.", false),
        e("goblet_squat", "Goblet squat", listOf("gym", "home"), "dumbbells", listOf("quads", "glutes", "core"), 5.5, "Hold weight at chest, squat between knees.", false),
        e("db_row", "Dumbbell row", listOf("gym", "home"), "dumbbells", listOf("back", "lats"), 5.0, "Flat back, pull hip to ribcage.", false),
        e("push_up", "Push-up", listOf("gym", "home", "calisthenics", "martial_arts"), "bodyweight", listOf("chest", "triceps", "core"), 8.0, "Body straight, chest to fist height, full lockout. Camera rep counting supported.", true),
        e("db_shoulder_press", "Dumbbell shoulder press", listOf("gym", "home"), "dumbbells", listOf("shoulders", "triceps"), 5.0, "Press without arching the back.", false),
        e("db_lunge", "Walking lunge", listOf("gym", "home"), "dumbbells", listOf("quads", "glutes"), 5.5, "Long step, back knee toward floor.", false),
        e("glute_bridge", "Glute bridge", listOf("home", "calisthenics"), "mat", listOf("glutes", "hamstrings"), 4.0, "Drive through heels, pause at top.", false),
        e("band_pull_apart", "Band pull-apart", listOf("home", "gym"), "resistance_bands", listOf("rear_delts", "upper_back"), 3.5, "Straight arms, pull band to chest.", false),
        e("russian_twist", "Russian twist", listOf("home", "gym"), "bodyweight", listOf("core"), 4.0, "Rotate shoulders, not just arms.", false),
        e("mountain_climbers", "Mountain climbers", listOf("home", "calisthenics", "martial_arts"), "mat", listOf("core", "conditioning"), 8.0, "Quick knee drives, hips low. Time-based.", false),
        e("burpee", "Burpee", listOf("home", "calisthenics"), "bodyweight", listOf("full_body", "conditioning"), 8.0, "Chest to floor, jump up. Scale by stepping back.", false),
        e("bodyweight_squat", "Bodyweight squat", listOf("home", "calisthenics", "gym", "martial_arts"), "bodyweight", listOf("quads", "glutes"), 5.5, "Feet shoulder-width, full depth, tall chest. Camera rep counting supported.", true),
        e("lunge_bw", "Bodyweight lunge", listOf("home", "calisthenics"), "bodyweight", listOf("quads", "glutes"), 5.0, "Alternate legs, controlled tempo.", false),
        e("pike_push_up", "Pike push-up", listOf("calisthenics", "home"), "bodyweight", listOf("shoulders", "triceps"), 7.0, "Hips high, head to floor between hands.", false),
        e("inverted_row", "Inverted row", listOf("calisthenics", "home"), "pull_up_bar", listOf("back", "biceps"), 6.0, "Body straight, chest to bar.", false),
        e("dip", "Parallel bar dip", listOf("gym", "calisthenics"), "pull_up_bar", listOf("chest", "triceps"), 7.0, "Shoulders below elbows, press up.", false),
        e("side_plank", "Side plank", listOf("home", "calisthenics", "gym"), "mat", listOf("core"), 4.0, "Stack feet, hips high. Time-based.", false),
        e("hollow_hold", "Hollow hold", listOf("calisthenics", "home"), "mat", listOf("core"), 4.0, "Lower back pressed down. Time-based.", false),
        e("wall_sit", "Wall sit", listOf("home", "martial_arts"), "bodyweight", listOf("quads"), 4.5, "Thighs parallel to floor. Time-based.", false),
        e("jumping_rope", "Jump rope", listOf("home", "martial_arts", "calisthenics"), "bodyweight", listOf("conditioning", "calves"), 11.0, "Small hops, wrists turn the rope. Time-based.", false),
        e("shadow_sparring", "Shadow sparring", listOf("martial_arts"), "bodyweight", listOf("conditioning", "full_body"), 7.0, "Visualize an opponent, work footwork and combos. Time-based.", false),
        e("kihon_basics", "Kihon basics (stance & punch drills)", listOf("martial_arts"), "bodyweight", listOf("full_body", "skill"), 5.0, "Practice stances, punches, blocks in lines.", false),
        e("mae_geri_drill", "Mae geri (front kick) drill", listOf("martial_arts"), "bodyweight", listOf("legs", "hips", "skill"), 6.0, "Chamber, extend, retract with balance.", false),
        e("mawashi_geri_drill", "Mawashi geri (roundhouse) drill", listOf("martial_arts"), "bodyweight", listOf("legs", "core", "skill"), 6.5, "Hip rotation through the kick, pivot the support foot.", false),
        e("kata_practice", "Kata practice", listOf("martial_arts"), "bodyweight", listOf("full_body", "skill"), 5.5, "Run kata sections or full kata; note the focus points.", false),
        e("pad_work", "Pad work combos", listOf("martial_arts"), "bodyweight", listOf("conditioning", "full_body"), 9.0, "Partner or bag rounds. Log rounds, time, and RPE.", false),
        e("agility_ladder", "Agility ladder drills", listOf("martial_arts", "home"), "bodyweight", listOf("conditioning", "feet"), 7.0, "Quick feet patterns, head up. Time-based.", false),
        e("horse_stance_hold", "Horse stance hold", listOf("martial_arts", "home"), "bodyweight", listOf("quads", "core"), 4.5, "Low wide stance, back straight. Time-based.", false),
    )

    val templates: List<WorkoutTemplate> = listOf(
        WorkoutTemplate("gym_strength_full_body_a", "Full-body strength A", "gym", "strength", 3, listOf(
            TemplateBlock("back_squat", 4, "5", 180, 7.5),
            TemplateBlock("bench_press", 4, "5", 180, 7.5),
            TemplateBlock("barbell_row", 3, "8", 120, 7.0),
            TemplateBlock("plank", 3, "45s", 60, null),
        )),
        WorkoutTemplate("gym_hypertrophy_upper", "Upper-body hypertrophy", "gym", "body_composition", 4, listOf(
            TemplateBlock("incline_db_press", 4, "8-12", 90, 8.0),
            TemplateBlock("lat_pulldown", 4, "8-12", 90, 8.0),
            TemplateBlock("lateral_raise", 3, "12-15", 60, 8.0),
            TemplateBlock("tricep_pushdown", 3, "10-15", 60, 8.0),
            TemplateBlock("bicep_curl", 3, "10-12", 60, 8.0),
        )),
        WorkoutTemplate("home_full_body_bw", "Home full body (no equipment)", "home", "general_wellness", 3, listOf(
            TemplateBlock("bodyweight_squat", 4, "12-15", 90, 7.0),
            TemplateBlock("push_up", 4, "8-12", 90, 7.0),
            TemplateBlock("glute_bridge", 3, "12-15", 60, 7.0),
            TemplateBlock("plank", 3, "40s", 60, null),
        )),
        WorkoutTemplate("calisthenics_foundations", "Calisthenics foundations", "calisthenics", "strength", 3, listOf(
            TemplateBlock("pull_up", 5, "3-6", 150, 8.0),
            TemplateBlock("push_up", 5, "10-15", 120, 7.5),
            TemplateBlock("bodyweight_squat", 4, "15-20", 90, 7.0),
            TemplateBlock("hollow_hold", 4, "20-30s", 60, null),
        )),
        WorkoutTemplate("karate_session", "Karate session", "martial_arts", "martial_arts", 3, listOf(
            TemplateBlock("jumping_rope", 3, "120s", 60, 6.0),
            TemplateBlock("kihon_basics", 4, "180s", 60, 6.5),
            TemplateBlock("kata_practice", 4, "240s", 90, 6.0),
            TemplateBlock("pad_work", 5, "120s", 60, 8.0),
            TemplateBlock("horse_stance_hold", 3, "60s", 60, 7.0),
        )),
        WorkoutTemplate("conditioning_intervals", "Conditioning intervals", "home", "conditioning", 2, listOf(
            TemplateBlock("jumping_rope", 4, "60s", 60, 7.5),
            TemplateBlock("burpee", 4, "10", 90, 8.0),
            TemplateBlock("mountain_climbers", 4, "40s", 45, 7.5),
        )),
    )

    fun exerciseById(id: String): Exercise? = exercises.find { it.id == id }

    private fun f(id: String, name: String, kcal: Double, p: Double, c: Double, fat: Double,
                  portion: Double, portionLabel: String, tags: List<String>, meals: List<String>, region: String) =
        FoodEntry(id, name, kcal, p, c, fat, portion, portionLabel, tags, meals, region)

    private fun e(id: String, name: String, modes: List<String>, equipment: String, muscles: List<String>,
                  met: Double, instructions: String, poseSupported: Boolean) =
        Exercise(id, name, modes, equipment, muscles, met, instructions, poseSupported)
}
