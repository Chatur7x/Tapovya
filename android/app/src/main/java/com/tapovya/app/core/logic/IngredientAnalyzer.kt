package com.tapovya.app.core.logic

import com.tapovya.app.core.model.IngredientFinding
import com.tapovya.app.core.model.ProductAlternative
import com.tapovya.app.core.model.ProductAnalysisResult

/**
 * On-device ingredient analysis (offline mirror of the backend agent).
 * Same KB rules; unknowns are reported as unknown — never guessed.
 */
object IngredientAnalyzer {

    private data class Entry(
        val name: String,
        val aliases: List<String>,
        val category: String,
        val allergen: String? = null,
        val addedSugar: Boolean = false,
        val irritant: Boolean = false,
        val note: String? = null,
    )

    private val kb: Map<String, Entry> = listOf(
        Entry("Water", listOf("aqua", "eau"), "solvent"),
        Entry("Wheat flour", listOf("maida", "atta", "refined wheat flour", "wheat flour", "enriched wheat flour"), "grain", allergen = "wheat_gluten", note = "Contains gluten (wheat)."),
        Entry("Whole-wheat flour", listOf("whole wheat flour", "wholemeal flour"), "grain", allergen = "wheat_gluten"),
        Entry("Rice", listOf("rice flour", "brown rice flour"), "grain"),
        Entry("Sugar", listOf("sucrose", "cane sugar", "table sugar"), "sweetener", addedSugar = true),
        Entry("Glucose", listOf("dextrose", "glucose syrup", "corn glucose"), "sweetener", addedSugar = true),
        Entry("Fructose", listOf("fruit sugar", "high fructose syrup", "high-fructose corn syrup", "hfcs"), "sweetener", addedSugar = true),
        Entry("Maltodextrin", listOf("maltodextrin"), "sweetener", addedSugar = true),
        Entry("Malt extract", listOf("barley malt", "malt syrup"), "sweetener", addedSugar = true, allergen = "wheat_gluten"),
        Entry("Honey", listOf("honey"), "sweetener", addedSugar = true),
        Entry("Jaggery", listOf("gur", "palm jaggery"), "sweetener", addedSugar = true),
        Entry("Invert syrup", listOf("invert sugar", "invert sugar syrup", "golden syrup"), "sweetener", addedSugar = true),
        Entry("Lactose", listOf("lactose", "milk sugar"), "sweetener", addedSugar = true, allergen = "milk"),
        Entry("Palm oil", listOf("palm kernel oil", "palm fat"), "fat"),
        Entry("Palm olein", listOf("palm olein"), "fat"),
        Entry("Hydrogenated vegetable oil", listOf("partially hydrogenated oil", "vanaspati"), "fat", note = "May contain trans fats if partially hydrogenated."),
        Entry("Sunflower oil", listOf("sunflower seed oil"), "fat"),
        Entry("Mustard oil", listOf("sarson oil"), "fat", allergen = "mustard"),
        Entry("Peanut oil", listOf("groundnut oil", "arachis oil"), "fat", allergen = "peanuts"),
        Entry("Milk solids", listOf("skimmed milk powder", "milk powder", "milk", "cream", "butter", "butterfat"), "dairy", allergen = "milk"),
        Entry("Casein", listOf("sodium caseinate", "calcium caseinate", "milk protein"), "protein", allergen = "milk"),
        Entry("Whey protein", listOf("whey protein concentrate", "whey protein isolate", "whey solids"), "protein", allergen = "milk"),
        Entry("Soy protein", listOf("soya protein", "soy protein isolate", "textured soy protein"), "protein", allergen = "soy"),
        Entry("Soy lecithin", listOf("soya lecithin", "lecithin"), "emulsifier", allergen = "soy"),
        Entry("Egg", listOf("whole egg", "egg white", "egg yolk", "albumen"), "protein", allergen = "eggs"),
        Entry("Peanuts", listOf("groundnut", "peanut butter", "peanut pieces"), "nut", allergen = "peanuts"),
        Entry("Almonds", listOf("almond", "badam"), "nut", allergen = "tree_nuts"),
        Entry("Cashews", listOf("cashew", "cashewnut"), "nut", allergen = "tree_nuts"),
        Entry("Walnuts", listOf("walnut"), "nut", allergen = "tree_nuts"),
        Entry("Sesame", listOf("sesame seeds", "til seeds", "sesame oil", "tahini"), "seed", allergen = "sesame"),
        Entry("Mustard", listOf("mustard seed", "mustard powder", "mustard flour"), "spice", allergen = "mustard"),
        Entry("Fish", listOf("fish oil", "tuna", "anchovy", "sardine"), "protein", allergen = "fish"),
        Entry("Shellfish", listOf("shrimp", "prawn", "crab", "crustacean", "lobster"), "protein", allergen = "shellfish"),
        Entry("Gluten", listOf("vital wheat gluten"), "protein", allergen = "wheat_gluten"),
        Entry("Barley", listOf("barley flour"), "grain", allergen = "wheat_gluten"),
        Entry("Oats", listOf("rolled oats", "oat flour", "oatmeal"), "grain", note = "Often cross-contaminated with gluten."),
        Entry("Salt", listOf("iodised salt", "sea salt", "sodium chloride", "common salt"), "mineral"),
        Entry("Raising agents", listOf("baking soda", "sodium bicarbonate", "baking powder"), "additive"),
        Entry("Yeast", listOf("baker's yeast", "inactive yeast"), "microbial"),
        Entry("Cocoa solids", listOf("cocoa", "cocoa powder", "cacao"), "plant"),
        Entry("Cocoa butter", listOf("cocoa butter"), "fat"),
        Entry("Coffee", listOf("coffee extract", "instant coffee", "caffeine"), "plant"),
        Entry("Tea extract", listOf("green tea extract", "black tea"), "plant"),
        Entry("Flavouring", listOf("artificial flavours", "artificial flavors", "nature identical flavouring", "natural flavours", "added flavours", "permitted flavours", "flavouring substances"), "flavouring", note = "Broad proprietary family; not a safety verdict."),
        Entry("MSG", listOf("monosodium glutamate", "e621", "flavour enhancer 621"), "additive"),
        Entry("Citric acid", listOf("e330"), "additive"),
        Entry("Ascorbic acid", listOf("vitamin c", "e300"), "additive"),
        Entry("Tocopherols", listOf("vitamin e", "e306", "mixed tocopherols"), "additive"),
        Entry("Potassium sorbate", listOf("e202"), "preservative"),
        Entry("Sodium benzoate", listOf("e211"), "preservative"),
        Entry("Sulphites", listOf("sodium metabisulphite", "sodium metabisulfite", "e223", "sulphur dioxide", "e220"), "preservative", note = "Sulphites affect sensitive individuals."),
        Entry("Acidity regulators", listOf("malic acid", "lactic acid", "sodium citrate"), "additive"),
        Entry("Emulsifier 471", listOf("e471", "mono- and diglycerides"), "emulsifier", note = "Can be plant- or animal-derived."),
        Entry("Guar gum", listOf("e412"), "thickener"),
        Entry("Xanthan gum", listOf("e415"), "thickener"),
        Entry("Caramel colour", listOf("caramel", "e150"), "colour"),
        Entry("Annatto", listOf("e160b"), "colour"),
        Entry("Turmeric", listOf("curcumin", "haldi", "e100"), "spice"),
        Entry("Chilli", listOf("chili", "red chilli", "cayenne", "paprika extract"), "spice"),
        Entry("Salicylic acid", listOf("bha", "beta hydroxy acid"), "active", irritant = true, note = "Exfoliating acid; avoid with aspirin allergy; use SPF."),
        Entry("Glycolic acid", listOf("aha", "alpha hydroxy acid"), "active", irritant = true, note = "Increases sun sensitivity; introduce gradually."),
        Entry("Retinol", listOf("retinyl palmitate", "vitamin a"), "active", irritant = true, note = "Can irritate; avoid during pregnancy; use SPF."),
        Entry("Niacinamide", listOf("vitamin b3", "nicotinamide"), "active"),
        Entry("Hyaluronic acid", listOf("sodium hyaluronate"), "humectant"),
        Entry("Glycerin", listOf("glycerine", "glycerol"), "humectant"),
        Entry("Dimethicone", listOf("cyclopentasiloxane", "silicone", "silica"), "silicone"),
        Entry("SLS", listOf("sodium lauryl sulfate", "sodium laureth sulfate", "sles"), "surfactant", irritant = true, note = "Can be drying with frequent use."),
        Entry("Fragrance", listOf("parfum", "perfume", "aroma"), "flavouring", irritant = true, note = "Leading irritation source for sensitive skin."),
        Entry("Essential oils", listOf("lavender oil", "tea tree oil", "peppermint oil", "eucalyptus oil"), "botanical", irritant = true),
        Entry("Alcohol denat.", listOf("denatured alcohol", "sd alcohol", "isopropyl alcohol"), "solvent", irritant = true, note = "Drying in leave-on products."),
        Entry("Zinc oxide", listOf("titanium dioxide"), "uv_filter"),
        Entry("Avobenzone", listOf("octinoxate", "octocrylene", "oxybenzone", "homosalate"), "uv_filter"),
        Entry("Coconut oil", listOf("cocos nucifera oil"), "fat", allergen = "coconut", note = "Comedogenic for some skin types."),
        Entry("Shea butter", listOf("butyrospermum parkii butter"), "fat"),
        Entry("Urea", listOf("urea"), "humectant"),
        Entry("Colour lakes", listOf("tartrazine", "sunset yellow", "carmoisine", "ponceau 4r"), "colour"),
        Entry("Corn starch", listOf("cornstarch", "maize starch", "modified starch"), "grain"),
        Entry("Chickpea flour", listOf("besan", "gram flour"), "grain"),
        Entry("Onion powder", listOf("dehydrated onion"), "plant"),
        Entry("Garlic powder", listOf("dehydrated garlic"), "plant"),
        Entry("Spices", listOf("spice mix", "masala", "curry powder"), "spice"),
        Entry("Malt vinegar", listOf("vinegar"), "additive", allergen = "wheat_gluten", note = "Malt vinegar is barley-derived."),
        Entry("Vitamins", listOf("thiamin", "riboflavin", "niacin", "folic acid", "vitamin d", "vitamin b12", "iron"), "additive"),
    ).flatMap { e -> (listOf(e.name.lowercase()) + e.aliases.map { it.lowercase() }).map { it to e } }.toMap()

    private val allergenLabels = mapOf(
        "milk" to "milk", "eggs" to "eggs", "peanuts" to "peanuts", "tree_nuts" to "tree nuts",
        "soy" to "soy", "wheat_gluten" to "wheat/gluten", "fish" to "fish", "shellfish" to "shellfish",
        "sesame" to "sesame", "mustard" to "mustard", "coconut" to "coconut",
    )

    private val splitRegex = Regex("[,;•·]| and (?=[a-z])")

    fun parseIngredientList(text: String): List<String> {
        val cleaned = text.replace(Regex("\\(\\d+(\\.\\d+)?%?\\)"), " ")
            .replace("contains:", " ").replace("ingredients:", " ")
        return cleaned.split(splitRegex)
            .map { it.trim('.', ' ', '-', '\t') }
            .filter { it.length > 1 }
            .take(80)
    }

    fun match(name: String): IngredientFinding {
        val lowered = name.lowercase().trim()
        kb[lowered]?.let { return toFinding(it) }
        // substring pass for "roasted peanuts" -> peanuts etc.
        for ((alias, entry) in kb) {
            if (alias.length > 4 && lowered.contains(alias)) return toFinding(entry)
        }
        return IngredientFinding(name = name, matched = false, note = "Not in the reference knowledge base — no guess made.")
    }

    private fun toFinding(e: Entry) = IngredientFinding(
        name = e.name, matched = true, category = e.category, allergenGroup = e.allergen,
        isAddedSugar = e.addedSugar, irritant = e.irritant, note = e.note,
    )

    fun analyze(
        ingredientText: String?,
        barcode: String? = null,
        productName: String? = null,
        source: String = "local_rules",
    ): ProductAnalysisResult {
        val text = ingredientText?.trim().orEmpty()
        if (text.isEmpty()) {
            return ProductAnalysisResult(
                status = "insufficient_data", source = source, analyzedAtEpochMs = System.currentTimeMillis(),
                productName = productName, barcode = barcode, ingredients = emptyList(),
                allergenHits = emptyList(), addedSugars = emptyList(), unknownCount = 0,
                totalIngredients = 0, alternatives = emptyList(),
                dataFreshness = null,
                disclaimer = "Not enough data to analyze this product. Type or paste the ingredient list from the label to get an analysis.",
            )
        }
        val names = parseIngredientList(text)
        val findings = names.map { match(it) }
        val matched = findings.filter { it.matched }
        val allergenHits = matched.mapNotNull { it.allergenGroup }
            .mapNotNull { allergenLabels[it] }.distinct().sorted()
        val addedSugars = matched.filter { it.isAddedSugar }.map { it.name }
        val firstIsRefinedGrain = matched.firstOrNull()?.category == "grain" &&
            !findings.firstOrNull()?.name.orEmpty().contains("whole", ignoreCase = true)

        val alternatives = buildList {
            if (addedSugars.size >= 3) {
                add(ProductAlternative(
                    "Compare with a lower-sugar version",
                    "${addedSugars.size} added-sugar entries appear on this label. A version with fewer sweeteners lowers added-sugar intake.",
                ))
            }
            if (matched.any { it.name == "Hydrogenated vegetable oil" }) {
                add(ProductAlternative("Look for non-hydrogenated fat versions",
                    "Partially hydrogenated oils can contain trans fats; many products offer versions with regular oils."))
            }
            if (firstIsRefinedGrain) {
                add(ProductAlternative("Try a whole-grain version",
                    "The first ingredient is a refined grain, so it is the largest component. Whole-grain versions retain fiber."))
            }
            if (matched.any { it.name == "Sulphites" }) {
                add(ProductAlternative("Consider fresh or frozen versions",
                    "Sulphite preservatives bother sensitive individuals; fresh/frozen versions usually omit them."))
            }
            if (matched.any { it.name == "Fragrance" }) {
                add(ProductAlternative("Fragrance-free variants",
                    "Fragrance is a common irritation source; fragrance-free variants exist for most categories."))
            }
        }

        return ProductAnalysisResult(
            status = "analyzed", source = source, analyzedAtEpochMs = System.currentTimeMillis(),
            productName = productName, barcode = barcode, ingredients = findings,
            allergenHits = allergenHits, addedSugars = addedSugars,
            unknownCount = findings.count { !it.matched }, totalIngredients = findings.size,
            alternatives = alternatives,
            dataFreshness = "Analyzed on-device from user-entered label text.",
            disclaimer = ProductAnalysisResult.DISCLAIMER,
        )
    }

    /** Intersect product allergens with the user's allergy list (safety gate). */
    fun allergenConflicts(analysis: ProductAnalysisResult, userAllergies: List<String>): List<String> =
        userAllergies.filter { allergy -> analysis.allergenHits.any { it.equals(allergy.replace("_", " "), ignoreCase = true) || it == allergy } }
}
