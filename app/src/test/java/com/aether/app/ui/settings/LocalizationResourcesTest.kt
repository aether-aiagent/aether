package com.aether.app.ui.settings

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class LocalizationResourcesTest {
    private fun rawStrings(locale: String): Map<String, String> = buildMap {
        File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                .getElementsByTagName("string")
            for (index in 0 until nodes.length) {
                val node = nodes.item(index) as Element
                if (node.getAttribute("translatable") == "false") continue
                val name = node.getAttribute("name")
                assertFalse("Duplicate resource $name", containsKey(name))
                put(name, node.textContent)
            }
        }
    }

    // Existing localized resources remain mandatory. These reviewed Studio extension
    // files shipped only in English and Russian; Android falls back to values/.
    // Exact key-set fingerprints catch unreviewed additions or removals.
    private val reviewedExtensionFiles = mapOf(
        "aether_automation_search.xml" to "f18fa053911bd13fbc23e416b3284d8c33a7da50ae0c5d50eebad1b8c8de9e93", // 6 strings
        "aether_coding_guides.xml" to "ac13c81f417dc582bfb455a0a10d2ef1007616a6ff1374de10a98a2d93d9ac10", // 6 strings
        "aether_compact_starters.xml" to "091c75aa2e1059a60392ceb654b269433106225ea062f1f8c6db8b98d5f78fd8", // 5 strings
        "aether_context_budget.xml" to "625be30637a11df122d4c1224227b59fa58a21dc2b9c0da2debfcbfb343c6322", // 3 strings
        "aether_diff_review.xml" to "aa86944e28c14a6fb0b82067d34b769a8c8c7a3be8613050560e51e07b286c55", // 6 strings
        "aether_file_review_export.xml" to "4725e93eab91da8b2d4fb9799b5be1cb0b929420031da04505851c915690a1c8", // 12 strings
        "aether_home.xml" to "67acd100b7f1721c867dd28b6d2ba980e652ea6284ead1a20e1aa9da8775387d", // 3 strings
        "aether_line_actions.xml" to "02af3a28f8b839a6efa5c12b4e7e6f18890b94e994a88f69ae95c7589596e1d1", // 6 strings
        "aether_model_config.xml" to "b291423ecaae6a2e6c1ecc033db4d383a7630f316ece5be20c4bbf68a3470621", // 2 strings
        "aether_palette_pack.xml" to "f647cd8ef788b7f0bb6fa6e4dbffe18a374a7c8035ac9ac70c8dabbcab4fd87c", // 9 strings
        "aether_project_preflight.xml" to "0226622ad44aaf9301e102b05faae6a9715a225e92ba34a93ed48ab9d6f68942", // 9 strings
        "aether_queue.xml" to "78fa7b41b2f16371b579f0da6774a3d351222ff1b40a3b47a659a761ea883568", // 3 strings
        "aether_recent_files.xml" to "68f5b6b9fc5bce5aa7614546f276903ecb6bab4b479bab3a9a9a9f9fcb9d586e", // 1 strings
        "aether_reference_ui.xml" to "177f53edb432b12e92787a7591decdf2910c0c238ac8dadf0bb2999c07bc51a7", // 9 strings
        "aether_reply_actions.xml" to "0c970e595640838e8c4ea579af1b85ec9bad2a547b84821d6be7b2248d6e5e3c", // 3 strings
        "aether_shared_session.xml" to "6f5443e1d27a26670124fb3ce7d93eb43dd7ee45c60ea050fe363db43527ce5a", // 34 strings
        "aether_source_lens.xml" to "29e1a9349f13f1ba20d841f2aac9b9453309dccba1755db8159cc130e6e4f689", // 4 strings
        "aether_starters.xml" to "23c1ef2be6528cee6509f0b3cfad0e4d222b2c1a0ad05b445dc3850b7e030052", // 14 strings
        "aether_studio_polish.xml" to "090008edd08a65eedff15783a502b601b09ba7668b7dd5afc62e3adf7d5fd1ef", // 2 strings
        "aether_studio_strings.xml" to "36ec15a9e880dda1ab1ec969a769f46cda9df875a213f905bfb73c58e4504759", // 23 strings
        "aether_thread_fix.xml" to "92cfad350789cedc5d407c8b8eee12f63612e5a992ce2c85032734b8d21625ce", // 5 strings
        "aether_work_chat.xml" to "ac4aefb6fd136ff5e23e12b6c8b3979f0f887361208bc1e605d0497530829951", // 2 strings
        "bench_handoff.xml" to "2d424647613213875d88c126f44743d76bd57e9f89028c1f629b24c1938377e2", // 11 strings
        "bench_recorded_check.xml" to "537b645e449b7aa3060c71488392855e877dd46ab6ba9b8fcb8df9bd67f6a607", // 7 strings
        "bench_turn_review.xml" to "e0862a43a17a80b9af51ba3044edb46f7327b48ee1e7049d74b000de72d29418", // 6 strings
        "code_workspace.xml" to "1e8983fbed05b52c5f75c04330ca90ee1394f52c94048d9a8cb464c9b680518a", // 90 strings
        "compact_agent_strings.xml" to "74abef5bb7f0fbd12dcc42bbcebd12948c2b5eefe99b6589a254662de3c34057", // 6 strings
        "composer_match.xml" to "322fc3155bdf17d42d48095f370fb38f8a2d8bbcd19c7029b256c34420f6db31", // 1 strings
        "decision_journal.xml" to "dca0d6b60290f9452b8db426b25262cfc3ef8fd0dc8da9110da76b4c4a7c2593", // 9 strings
        "developer_panel.xml" to "e09a33ef0db77976c52ccc30e10062dd7e58005c3d7aed05ef838b29f33c8b2b", // 17 strings
        "diff_quality.xml" to "f515b3ad4773b7022b84cc4c4495d80ff1eb41ed626906b232a8794af81e00f1", // 6 strings
        "diff_quality_direction.xml" to "cbf4ffcd5885da2f03c33b43c1d9afdbddd8cc72a32d9c750fef8c1506a3bf89", // 1 strings
        "dotcut_voice.xml" to "e2284d71e90705a6892a27305b05648176e53ce2ec82f20b65da18f0bf3b2f9b", // 5 strings
        "folder_display.xml" to "846232b8dc171ceebce809e29fc1f9eee13d6106afe4b6efd7dbbaec988fc5b7", // 11 strings
        "forge_recipes.xml" to "711b781c329d9e2fbb58aaf4a6a41a82c47768cf2ec0963999cc5fad804fd46b", // 10 strings
        "forge_selection.xml" to "ce2b0f9f9a32b855a7bd5b3d22bfe76352f74326f9e7979e56ea9e10d21d1d36", // 5 strings
        "forge_source_lens.xml" to "7ede94331dedca2f0cca46b385ced579fe1c31cd1aa56e9441e031391428622f", // 3 strings
        "handoff.xml" to "0b15b328c9026f6b581f7e604220fce81233e2c7201d13411c6a45533cf40c7d", // 8 strings
        "knowledge_export.xml" to "47922aae8421d12d0bdaabc41fbda96477d8be2e46c44c7b1fcabaf343711567", // 5 strings
        "local_edit_recipe.xml" to "6c81e2e49a9d49b151000600fd9a508fd60c00da8bdee7a04ccb5e7ab6844146", // 29 strings
        "local_engine_glass.xml" to "bfd3c8591200bc6e7ce5b8c4c95f31dcfb00ffc8880ff9ab29018b95ee6121d0", // 2 strings
        "mobile_hub.xml" to "9e698dc12c49ca9886d48efaf58c184837b12663d33962d01ef42bbc6ca32881", // 8 strings
        "mobile_markdown.xml" to "3156e88ac849e282bec2e6501b7717e1bf3220a978e907d82b26b2fc552d8e5d", // 4 strings
        "mobile_pr_draft.xml" to "4734acc93e2bf03f2fbc0cd36c021460817a76691a637ba036af66addb900fcc", // 17 strings
        "mobile_resume_work.xml" to "8e5db867623120c5abfa060f87e8ee0692ee4670b59449dee8d1c7942ad5d02b", // 1 strings
        "mobile_rewind.xml" to "c57d8755b20d8b59fac75c27392543b317362fc5a62c17605adf6abedfebd377", // 6 strings
        "mobile_tool_receipts.xml" to "1a6e5b8f470a2de4c9d198b38049ba3f9a4a012499ad9dc079369c5cc7311fbe", // 2 strings
        "plan_precheck.xml" to "39e3b890d4914bd1d6df728143cb7bc12bacc342723c0713aa8eb924586dd4e7", // 7 strings
        "project_stack_hints.xml" to "5d4550c783ea1314cfc34e0cee61c7e1d07454e9f196cf0ec4f4f591b02077a8", // 4 strings
        "studio_stats_report.xml" to "120a5569027aeec9cfbbec199934a0ce442c665cde5182b6a23b7a93113236ae", // 9 strings
        "workbench_goal.xml" to "0b847ff1ea02e8afd5bae0dca307b89e21adddc6188b0538ba24ffbccf4f8a6a", // 7 strings
        "workbench_notebook.xml" to "db04079f455c0b723f68b6685a222f1779661b17bd44fda55dfbe12e60d20515", // 12 strings
    )

    private val reviewedFallbackKeys: Set<String> by lazy {
        buildSet {
            for ((name, expectedFingerprint) in reviewedExtensionFiles) {
                val file = File("src/main/res/values/$name")
                assertTrue("Reviewed default extension missing: $name", file.isFile)
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(file).getElementsByTagName("string")
                val keys = (0 until nodes.length).map { nodes.item(it) as Element }
                    .filter { it.getAttribute("translatable") != "false" }
                    .map { it.getAttribute("name") }.sorted()
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(keys.joinToString("\n").toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                assertEquals("Review changed English/Russian extension $name", expectedFingerprint, digest)
                addAll(keys)
            }
        }
    }

    private fun withReviewedFallbacks(
        defaults: Map<String, String>, localized: Map<String, String>, allowed: Set<String>, locale: String,
    ): Map<String, String> {
        val missing = defaults.keys - localized.keys
        val unexpected = missing - allowed
        assertTrue("Unreviewed missing translations in $locale: ${unexpected.sorted()}", unexpected.isEmpty())
        return defaults.filterKeys { it in missing } + localized
    }

    private fun strings(locale: String): Map<String, String> {
        val localized = rawStrings(locale)
        if (locale == "values" || locale == "values-ru") return localized
        return withReviewedFallbacks(rawStrings("values"), localized, reviewedFallbackKeys, locale)
    }

    @Test fun reviewedFallbacksPreserveExistingLocalizedValues() {
        val defaults = mapOf("old" to "English", "extension" to "Default")
        assertEquals(mapOf("old" to "Local", "extension" to "Default"),
            withReviewedFallbacks(defaults, mapOf("old" to "Local"), setOf("extension"), "test"))
        assertEquals(mapOf("old" to "Local", "extension" to "Translated"),
            withReviewedFallbacks(defaults, mapOf("old" to "Local", "extension" to "Translated"), setOf("extension"), "test"))
    }

    @Test fun unreviewedFallbackIsRejected() {
        val error = runCatching {
            withReviewedFallbacks(mapOf("old" to "Required"), emptyMap(), setOf("extension"), "test")
        }.exceptionOrNull()
        assertTrue(error is AssertionError)
        assertTrue(error?.message.orEmpty().contains("old"))
    }

    @Test fun chineseCoversEveryRequiredUiStringWithReviewedFallbacks() {
        assertEquals(strings("values").keys, strings("values-zh-rCN").keys)
    }

    @Test fun translatedTemplatesKeepValidArgumentTypesAndFormatSuccessfully() {
        val english = strings("values")
        val chinese = strings("values-zh-rCN")
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        english.forEach { (name, format) ->
            val expected = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            val translated = chinese.getValue(name)
            argument.findAll(translated).forEach {
                assertEquals("Unexpected format argument in $name", expected[it.groupValues[1].toInt()], it.groupValues[2].last())
            }
            if (expected.isNotEmpty()) {
                val args = Array<Any>(expected.keys.max()) { index ->
                    when (expected[index + 1]) { 'd' -> 2; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.ENGLISH, format, *args)
                String.format(Locale.SIMPLIFIED_CHINESE, translated, *args)
            }
        }
    }
    @Test fun russianCoversEveryTranslatableUiString() {
        assertEquals(strings("values").keys, strings("values-ru").keys)
    }

    @Test fun russianTemplatesPreserveValuesWithoutEnglishGrammarSuffixes() {
        val english = strings("values")
        val russian = strings("values-ru")
        // These arguments contain English words (file/files, reference/references) or the suffix s.
        // Russian supplies its own grammar; every count and user value is still required.
        val grammarOnly = mapOf("ui_in" to setOf(2, 4), "ui_use_workspace" to setOf(2),
            "ui_updated" to setOf(2), "ui_replace_in" to setOf(2),
            "ui_renamed_in_review_the_open_drafts_and" to setOf(2), "ui_rename_in" to setOf(2))
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        english.forEach { (name, format) ->
            val expected = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            val translated = russian.getValue(name)
            val actual = argument.findAll(translated).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            assertEquals("Format arguments in $name", expected.filterKeys { it !in grammarOnly[name].orEmpty() }, actual)
            if (expected.isNotEmpty()) {
                val args = Array<Any>(expected.keys.max()) { index ->
                    when (expected[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag("ru"), translated, *args)
            }
        }
    }

    @Test fun russianPluralsCoverEveryCountResourceAndRussianForms() {
        fun plurals(locale: String): Map<String, Map<String, String>> = buildMap {
            File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("plurals")
                for (index in 0 until nodes.length) {
                    val node = nodes.item(index) as Element
                    val items = node.getElementsByTagName("item")
                    put(node.getAttribute("name"), (0 until items.length).associate { item ->
                        val entry = items.item(item) as Element
                        entry.getAttribute("quantity") to entry.textContent
                    })
                }
            }
        }
        val english = plurals("values")
        val russian = plurals("values-ru")
        assertEquals(english.keys, russian.keys)
        russian.forEach { (name, forms) ->
            assertEquals(name, setOf("one", "few", "many", "other"), forms.keys)
            forms.values.forEach { form ->
                assertTrue(name, form.contains("%1\$d"))
                String.format(Locale.forLanguageTag("ru"), form, 21)
            }
        }
    }

    @Test fun indonesianCoversEveryRequiredUiStringWithReviewedFallbacks() {
        assertEquals(strings("values").keys, strings("values-in").keys)
    }

    @Test fun indonesianTemplatesPreserveValuesWithoutEnglishGrammarSuffixes() {
        val english = strings("values")
        val indonesian = strings("values-in")
        // These arguments contain English words (file/files, reference/references) or the suffix s.
        // Indonesian supplies its own grammar; every count and user value is still required.
        val grammarOnly = mapOf("ui_in" to setOf(2, 4), "ui_use_workspace" to setOf(2),
            "ui_updated" to setOf(2), "ui_replace_in" to setOf(2),
            "ui_renamed_in_review_the_open_drafts_and" to setOf(2), "ui_rename_in" to setOf(2))
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        english.forEach { (name, format) ->
            val expected = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            val translated = indonesian.getValue(name)
            val actual = argument.findAll(translated).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            assertEquals("Format arguments in $name", expected.filterKeys { it !in grammarOnly[name].orEmpty() }, actual)
            if (expected.isNotEmpty()) {
                val args = Array<Any>(expected.keys.max()) { index ->
                    when (expected[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag("id"), translated, *args)
            }
        }
    }

    @Test fun indonesianPluralsCoverEveryCountResourceAndIndonesianForms() {
        fun plurals(locale: String): Map<String, Map<String, String>> = buildMap {
            File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("plurals")
                for (index in 0 until nodes.length) {
                    val node = nodes.item(index) as Element
                    val items = node.getElementsByTagName("item")
                    put(node.getAttribute("name"), (0 until items.length).associate { item ->
                        val entry = items.item(item) as Element
                        entry.getAttribute("quantity") to entry.textContent
                    })
                }
            }
        }
        val english = plurals("values")
        val indonesian = plurals("values-in")
        assertEquals(english.keys, indonesian.keys)
        indonesian.forEach { (name, forms) ->
            assertEquals(name, setOf("other"), forms.keys)
            forms.values.forEach { form ->
                assertTrue(name, form.contains("%1\$d"))
                String.format(Locale.forLanguageTag("id"), form, 21)
            }
        }
    }

    @Test fun arabicCoversEveryRequiredUiStringWithReviewedFallbacks() {
        assertEquals(strings("values").keys, strings("values-ar").keys)
    }

    @Test fun arabicTemplatesPreserveValuesWithoutEnglishGrammarSuffixes() {
        val english = strings("values")
        val arabic = strings("values-ar")
        // These arguments contain English words (file/files, reference/references) or the suffix s.
        // Arabic supplies its own grammar; every count and user value is still required.
        val grammarOnly = mapOf("ui_in" to setOf(2, 4), "ui_use_workspace" to setOf(2),
            "ui_updated" to setOf(2), "ui_replace_in" to setOf(2),
            "ui_renamed_in_review_the_open_drafts_and" to setOf(2), "ui_rename_in" to setOf(2))
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        english.forEach { (name, format) ->
            val expected = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            val translated = arabic.getValue(name)
            val actual = argument.findAll(translated).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            assertEquals("Format arguments in $name", expected.filterKeys { it !in grammarOnly[name].orEmpty() }, actual)
            if (expected.isNotEmpty()) {
                val args = Array<Any>(expected.keys.max()) { index ->
                    when (expected[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag("ar"), translated, *args)
            }
        }
    }

    @Test fun arabicPluralsCoverEveryCountResourceAndArabicForms() {
        fun plurals(locale: String): Map<String, Map<String, String>> = buildMap {
            File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("plurals")
                for (index in 0 until nodes.length) {
                    val node = nodes.item(index) as Element
                    val items = node.getElementsByTagName("item")
                    put(node.getAttribute("name"), (0 until items.length).associate { item ->
                        val entry = items.item(item) as Element
                        entry.getAttribute("quantity") to entry.textContent
                    })
                }
            }
        }
        val english = plurals("values")
        val arabic = plurals("values-ar")
        assertEquals(english.keys, arabic.keys)
        arabic.forEach { (name, forms) ->
            assertEquals(name, setOf("zero", "one", "two", "few", "many", "other"), forms.keys)
            forms.values.forEach { form ->
                assertTrue(name, form.contains("%1\$d"))
                String.format(Locale.forLanguageTag("ar"), form, 21)
            }
        }
    }

    @Test fun persianCoversEveryRequiredUiStringWithReviewedFallbacks() {
        assertEquals(strings("values").keys, strings("values-fa").keys)
    }

    @Test fun persianTemplatesPreserveValuesWithoutEnglishGrammarSuffixes() {
        val english = strings("values")
        val persian = strings("values-fa")
        // These arguments contain English words (file/files, reference/references) or the suffix s.
        // Persian supplies its own grammar; every count and user value is still required.
        val grammarOnly = mapOf("ui_in" to setOf(2, 4), "ui_use_workspace" to setOf(2),
            "ui_updated" to setOf(2), "ui_replace_in" to setOf(2),
            "ui_renamed_in_review_the_open_drafts_and" to setOf(2), "ui_rename_in" to setOf(2))
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        english.forEach { (name, format) ->
            val expected = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            val translated = persian.getValue(name)
            val actual = argument.findAll(translated).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            assertEquals("Format arguments in $name", expected.filterKeys { it !in grammarOnly[name].orEmpty() }, actual)
            if (expected.isNotEmpty()) {
                val args = Array<Any>(expected.keys.max()) { index ->
                    when (expected[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag("fa"), translated, *args)
            }
        }
    }

    @Test fun persianPluralsCoverEveryCountResourceAndPersianForms() {
        fun plurals(locale: String): Map<String, Map<String, String>> = buildMap {
            File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("plurals")
                for (index in 0 until nodes.length) {
                    val node = nodes.item(index) as Element
                    val items = node.getElementsByTagName("item")
                    put(node.getAttribute("name"), (0 until items.length).associate { item ->
                        val entry = items.item(item) as Element
                        entry.getAttribute("quantity") to entry.textContent
                    })
                }
            }
        }
        val english = plurals("values")
        val persian = plurals("values-fa")
        assertEquals(english.keys, persian.keys)
        persian.forEach { (name, forms) ->
            assertEquals(name, setOf("one", "other"), forms.keys)
            forms.values.forEach { form ->
                assertTrue(name, form.contains("%1\$d"))
                String.format(Locale.forLanguageTag("fa"), form, 21)
            }
        }
    }

    @Test fun androidLanguageListDeclaresAllSupportedLanguages() {
        val locales = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/xml/locales_config.xml")).getElementsByTagName("locale")
        val tags = (0 until locales.length).map { (locales.item(it) as Element).getAttribute("android:name") }
        assertTrue(tags.containsAll(listOf("en", "zh-CN", "ru", "ar", "fa", "pt-BR", "de", "es", "ja", "id", "si", "vi", "tr", "ms", "th", "fr", "hi", "ko", "ta", "bn", "fil", "zh-Hant")))
    }

    @Test fun brazilianPortugueseCoversEveryUiResourceInItsOriginalGroup() = assertUiResourceCoverage("values-pt-rBR")

    @Test fun germanCoversEveryUiResourceInItsOriginalGroup() = assertUiResourceCoverage("values-de")

    @Test fun spanishCoversEveryUiResourceInItsOriginalGroup() = assertUiResourceCoverage("values-es")

    @Test fun japaneseCoversEveryUiResourceInItsOriginalGroup() = assertUiResourceCoverage("values-ja")

    @Test fun sinhalaCoversEveryUiResourceInItsOriginalGroup() = assertUiResourceCoverage("values-si")

    @Test fun vietnameseCoversEveryUiResourceInItsOriginalGroup() {
        assertUiResourceCoverage("values-vi")
        val vietnamese = strings("values-vi")
        strings("values").filterValues { it.startsWith("@string/") }.forEach { (name, reference) ->
            assertEquals("Resource reference $name", reference, vietnamese.getValue(name))
        }
    }

    @Test fun turkishCoversEveryUiResourceInItsOriginalGroup() {
        assertUiResourceCoverage("values-tr")
        val turkish = strings("values-tr")
        strings("values").filterValues { it.startsWith("@string/") }.forEach { (name, reference) ->
            assertEquals("Resource reference $name", reference, turkish.getValue(name))
        }
    }

    @Test fun malayCoversEveryUiResourceInItsOriginalGroup() {
        assertUiResourceCoverage("values-ms")
        val malay = strings("values-ms")
        strings("values").filterValues { it.startsWith("@string/") }.forEach { (name, reference) ->
            assertEquals("Resource reference $name", reference, malay.getValue(name))
        }
    }

    @Test fun thaiCoversEveryUiResourceInItsOriginalGroup() {
        assertUiResourceCoverage("values-th")
        val thai = strings("values-th")
        strings("values").filterValues { it.startsWith("@string/") }.forEach { (name, reference) ->
            assertEquals("Resource reference $name", reference, thai.getValue(name))
        }
    }

    private val additionalLocales = listOf(
        Triple("values-fr", "fr", setOf("one", "many", "other")),
        Triple("values-hi", "hi", setOf("one", "other")),
        Triple("values-ko", "ko", setOf("other")),
        Triple("values-ta", "ta", setOf("one", "other")),
        Triple("values-bn", "bn", setOf("one", "other")),
        Triple("values-b+fil", "fil", setOf("one", "other")),
        Triple("values-b+zh+Hant", "zh-Hant", setOf("other")),
    )

    @Test fun additionalLanguagesCoverEveryResourceAndKeepReferences() {
        additionalLocales.forEach { (folder, _, _) ->
            assertUiResourceCoverage(folder)
            val translated = strings(folder)
            strings("values").filterValues { it.startsWith("@string/") }.forEach { (name, reference) ->
                assertEquals("Resource reference $folder/$name", reference, translated.getValue(name))
            }
        }
    }

    @Test fun additionalLanguagesPreserveFormattingAndTechnicalValues() {
        additionalLocales.forEach { (folder, tag, _) -> assertFormattingAndTechnicalValues(folder, tag) }
    }

    @Test fun additionalLanguagesPreserveAllPluralArgumentsAndForms() {
        additionalLocales.forEach { (folder, tag, forms) ->
            assertPluralCoverage(folder, tag, forms, preserveAllArguments = true)
        }
    }

    private fun assertUiResourceCoverage(resourceFolder: String) {
        assertEquals(strings("values").keys, strings(resourceFolder).keys)
        for (group in listOf("strings.xml", "ui_strings.xml", "ui_extra_strings.xml", "rich_strings.xml")) {
            fun names(locale: String): Set<String> {
                val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(File("src/main/res/$locale/$group")).documentElement.childNodes
                return (0 until root.length).mapNotNull { root.item(it) as? Element }
                    .filter { it.tagName in setOf("string", "plurals") && it.getAttribute("translatable") != "false" }
                    .map { it.getAttribute("name") }.toSet()
            }
            assertEquals("Resource group $group", names("values"), names(resourceFolder))
        }
    }

    @Test fun brazilianPortuguesePreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-pt-rBR", "pt-BR")

    @Test fun germanPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-de", "de")

    @Test fun spanishPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-es", "es")

    @Test fun japanesePreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-ja", "ja")

    @Test fun sinhalaPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-si", "si")

    @Test fun vietnamesePreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-vi", "vi")

    @Test fun turkishPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-tr", "tr")

    @Test fun malayPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-ms", "ms")

    @Test fun thaiPreservesFormattingAndTechnicalValues() = assertFormattingAndTechnicalValues("values-th", "th")

    private fun assertFormattingAndTechnicalValues(resourceFolder: String, languageTag: String) {
        val english = strings("values")
        val translations = strings(resourceFolder)
        // These arguments supply English grammar, rather than counts or user values.
        val grammarOnly = mapOf("ui_in" to setOf(2, 4), "ui_use_workspace" to setOf(2),
            "ui_updated" to setOf(2), "ui_replace_in" to setOf(2),
            "ui_renamed_in_review_the_open_drafts_and" to setOf(2), "ui_rename_in" to setOf(2))
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        val url = Regex("https?://[^\\s<>\"\\\\]+")
        english.forEach { (name, format) ->
            val translated = translations.getValue(name)
            val expected = argument.findAll(format).filter {
                it.groupValues[1].toInt() !in grammarOnly[name].orEmpty()
            }.map { it.value }.sorted().toList()
            assertEquals("Format arguments in $name", expected,
                argument.findAll(translated).map { it.value }.sorted().toList())
            assertEquals("URLs in $name", url.findAll(format).map { it.value }.toList(),
                url.findAll(translated).map { it.value }.toList())
            val types = argument.findAll(format).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
            if (types.isNotEmpty()) {
                val args = Array<Any>(types.keys.max()) { index ->
                    when (types[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag(languageTag), translated, *args)
            }
            for (token in listOf("Shizuku", "Aether", "GitHub", "CodeGraph", "localhost", "mcpServers")) {
                assertEquals("Technical value $token in $name", format.split(token).size, translated.split(token).size)
            }
        }
        for (name in english.keys.filter { it.startsWith("settings_language_") &&
            it.substringAfter("settings_language_") in setOf("english", "chinese", "russian", "arabic", "persian", "indonesian", "portuguese", "german", "spanish", "japanese", "sinhala", "vietnamese", "turkish", "malay", "thai", "french", "hindi", "korean", "tamil", "bengali", "filipino", "traditional_chinese") }) {
            assertEquals("Native language name $name", english.getValue(name).removeSurrounding("\""),
                translations.getValue(name).removeSurrounding("\""))
        }
    }

    @Test fun brazilianPortuguesePluralsPreserveCountsAndCoverOneAndOther() = assertPluralCoverage("values-pt-rBR", "pt-BR")

    @Test fun germanPluralsPreserveCountsAndCoverOneAndOther() = assertPluralCoverage("values-de", "de")

    @Test fun spanishPluralsPreserveCountsAndCoverOneAndOther() = assertPluralCoverage("values-es", "es")

    @Test fun japanesePluralsPreserveCountsAndUseOther() = assertPluralCoverage("values-ja", "ja", setOf("other"))

    @Test fun sinhalaPluralsPreserveCountsAndCoverOneAndOther() = assertPluralCoverage("values-si", "si")

    @Test fun vietnamesePluralsPreserveCountsAndUseOther() =
        assertPluralCoverage("values-vi", "vi", setOf("other"), preserveAllArguments = true)

    @Test fun turkishPluralsPreserveAllArgumentsAndCoverOneAndOther() =
        assertPluralCoverage("values-tr", "tr", preserveAllArguments = true)

    @Test fun malayPluralsPreserveAllArgumentsAndUseOther() =
        assertPluralCoverage("values-ms", "ms", setOf("other"), preserveAllArguments = true)

    @Test fun thaiPluralsPreserveAllArgumentsAndUseOther() =
        assertPluralCoverage("values-th", "th", setOf("other"), preserveAllArguments = true)

    private fun assertPluralCoverage(resourceFolder: String, languageTag: String, quantities: Set<String> = setOf("one", "other"), preserveAllArguments: Boolean = false) {
        fun plurals(locale: String): Map<String, Map<String, String>> = buildMap {
            File("src/main/res/$locale").listFiles().orEmpty().filter { it.extension == "xml" }.forEach { file ->
                val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("plurals")
                for (index in 0 until nodes.length) {
                    val node = nodes.item(index) as Element
                    val items = node.getElementsByTagName("item")
                    put(node.getAttribute("name"), (0 until items.length).associate { item ->
                        val entry = items.item(item) as Element
                        entry.getAttribute("quantity") to entry.textContent
                    })
                }
            }
        }
        val english = plurals("values")
        val translated = plurals(resourceFolder)
        assertEquals(english.keys, translated.keys)
        val argument = Regex("%(\\d+)\\$([-+ #0,(]*\\d*(?:\\.\\d+)?[sdf])")
        translated.forEach { (name, forms) ->
            assertEquals(name, quantities, forms.keys)
            forms.values.forEach { form ->
                assertTrue(name, form.contains("%1\$d"))
                if (preserveAllArguments) {
                    assertEquals("Plural arguments in $name",
                        argument.findAll(english.getValue(name).getValue("other")).map { it.value }.sorted().toList(),
                        argument.findAll(form).map { it.value }.sorted().toList())
                }
                val types = argument.findAll(form).associate { it.groupValues[1].toInt() to it.groupValues[2].last() }
                val args = Array<Any>(types.keys.max()) { index ->
                    when (types[index + 1]) { 'd' -> 21; 'f' -> 2.5; else -> "sample" }
                }
                String.format(Locale.forLanguageTag(languageTag), form, *args)
            }
        }
    }

}
