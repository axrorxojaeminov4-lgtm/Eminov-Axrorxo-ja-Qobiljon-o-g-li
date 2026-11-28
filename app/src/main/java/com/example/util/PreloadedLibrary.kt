package com.example.util

import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.VocabSetEntity

data class SeedBundle(
    val folders: List<FolderEntity>,
    val sets: List<VocabSetEntity>,
    val cards: List<FlashcardEntity>
)

object PreloadedLibrary {
    fun buildSeedData(): SeedBundle {
        val now = System.currentTimeMillis()
        val fIelts = FolderEntity(
            id = "folder_ielts",
            name = "IELTS Mastery",
            colorHex = "#4F46E5",
            createdAt = now - 50000
        )
        val fMedical = FolderEntity(
            id = "folder_medical",
            name = "Medical English",
            colorHex = "#10B981",
            createdAt = now - 40000
        )
        val fCore = FolderEntity(
            id = "folder_core",
            name = "Core & Academic",
            colorHex = "#3B82F6",
            createdAt = now - 30000
        )

        val setIeltsAcademic = VocabSetEntity(
            id = "set_ielts_academic",
            title = "IELTS Academic Linking & Essays",
            description = "High-impact discourse markers and academic verbs essential for IELTS Writing Task 2 and Reading.",
            category = "IELTS Academic",
            coverColorHex = "#4F46E5",
            tags = listOf("IELTS", "Writing", "Band 8+"),
            folderId = fIelts.id,
            isFavorite = true,
            difficulty = "Advanced",
            isLibrarySample = true,
            createdAt = now - 60000
        )

        val setEssentialSample = VocabSetEntity(
            id = "set_essential_sample",
            title = "Essential Everyday & Reading Core",
            description = "Curated starter sample of high-frequency English–Uzbek vocabulary for daily reading fluency.",
            category = "4000 Essential English Words",
            coverColorHex = "#3B82F6",
            tags = listOf("Core", "Reading", "Sample"),
            folderId = fCore.id,
            difficulty = "Intermediate",
            isLibrarySample = true,
            createdAt = now - 55000
        )

        val setMedical = VocabSetEntity(
            id = "set_medical_clinical",
            title = "Clinical Medicine & Anatomy Essentials",
            description = "Key diagnostic, anatomical, and physiological terms with clear Uzbek translations.",
            category = "Medical English",
            coverColorHex = "#10B981",
            tags = listOf("Medical", "Clinical", "Anatomy"),
            folderId = fMedical.id,
            difficulty = "Advanced",
            isLibrarySample = true,
            createdAt = now - 50000
        )

        val setPhrasal = VocabSetEntity(
            id = "set_phrasal_verbs",
            title = "High-Frequency Phrasal Verbs & Idioms",
            description = "Natural spoken expressions for IELTS Speaking and everyday communication.",
            category = "Phrasal Verbs",
            coverColorHex = "#F59E0B",
            tags = listOf("Speaking", "Fluency", "Idioms"),
            folderId = fCore.id,
            difficulty = "Intermediate",
            isLibrarySample = true,
            createdAt = now - 45000
        )

        val setBusiness = VocabSetEntity(
            id = "set_business_english",
            title = "Business & Strategy Vocabulary",
            description = "Workplace, negotiation, and economic terms for professional communication.",
            category = "Business English",
            coverColorHex = "#8B5CF6",
            tags = listOf("Business", "Work", "Economics"),
            folderId = fCore.id,
            difficulty = "Intermediate",
            isLibrarySample = true,
            createdAt = now - 40000
        )

        val setAcademicReading = VocabSetEntity(
            id = "set_ielts_reading",
            title = "IELTS Reading & Research Verbs",
            description = "Academic verbs frequently tested in True/False/Not Given and passage analysis.",
            category = "IELTS Reading",
            coverColorHex = "#0EA5E9",
            tags = listOf("IELTS", "Reading", "Academic"),
            folderId = fIelts.id,
            difficulty = "Advanced",
            isLibrarySample = true,
            createdAt = now - 35000
        )

        val cards = mutableListOf<FlashcardEntity>()
        var offset = 1L

        fun addCard(
            setId: String,
            word: String,
            translation: String,
            definition: String,
            example: String,
            exampleTranslation: String,
            partOfSpeech: String,
            pronunciation: String,
            synonyms: List<String> = emptyList(),
            antonyms: List<String> = emptyList(),
            tags: List<String> = emptyList()
        ) {
            cards.add(
                FlashcardEntity(
                    id = "seed_${setId}_${offset}",
                    setId = setId,
                    word = word,
                    translation = translation,
                    definition = definition,
                    example = example,
                    exampleTranslation = exampleTranslation,
                    synonyms = synonyms,
                    antonyms = antonyms,
                    partOfSpeech = partOfSpeech,
                    pronunciation = pronunciation,
                    tags = tags,
                    createdAt = now - (10000 - offset * 100)
                )
            )
            offset++
        }

        // IELTS Academic
        addCard(
            setIeltsAcademic.id,
            "Nevertheless",
            "Shunga qaramay",
            "In spite of that; notwithstanding; all the same.",
            "Nevertheless, we decided to continue with the research.",
            "Shunga qaramay, tadqiqotni davom ettirishga qaror qildik.",
            "adverb",
            "/ˌnev.ə.ðəˈles/",
            listOf("Nonetheless", "However"),
            listOf("Therefore", "Consequently"),
            listOf("IELTS", "Academic")
        )
        addCard(
            setIeltsAcademic.id,
            "Initially",
            "Dastlab",
            "At the beginning; at first.",
            "Initially, the new policy faced strong criticism.",
            "Dastlab yangi siyosat keskin tanqidga uchradi.",
            "adverb",
            "/ɪˈnɪʃ.əl.i/",
            listOf("Originally", "At first"),
            listOf("Finally", "Ultimately"),
            listOf("IELTS", "Academic")
        )
        addCard(
            setIeltsAcademic.id,
            "Significant",
            "Muhim, sezilarli",
            "Sufficiently great or important to be worthy of attention.",
            "There was a significant increase in literacy rates.",
            "Savodxonlik darajasida sezilarli o'sish kuzatildi.",
            "adjective",
            "/sɪɡˈnɪf.ɪ.kənt/",
            listOf("Notable", "Substantial", "Crucial"),
            listOf("Trivial", "Minor"),
            listOf("IELTS", "Writing")
        )
        addCard(
            setIeltsAcademic.id,
            "Approach",
            "Yondashuv",
            "A way of dealing with a situation or problem.",
            "We need a fresh approach to urban transportation.",
            "Shahar transportiga yangicha yondashuv kerak.",
            "noun",
            "/əˈprəʊtʃ/",
            listOf("Method", "Strategy"),
            emptyList(),
            listOf("IELTS", "Academic")
        )
        addCard(
            setIeltsAcademic.id,
            "Substantial",
            "Salmoqli, katta",
            "Of considerable importance, size, or worth.",
            "Renewable energy requires substantial investment.",
            "Qayta tiklanuvchi energiya katta sarmoya talab qiladi.",
            "adjective",
            "/səbˈstæn.ʃəl/",
            listOf("Considerable", "Significant"),
            listOf("Negligible", "Slight"),
            listOf("IELTS", "Writing")
        )
        addCard(
            setIeltsAcademic.id,
            "Mitigate",
            "Yumshatmoq, kamaytirmoq",
            "To make less severe, serious, or painful.",
            "Planting trees helps mitigate climate change.",
            "Daraxt ekish iqlim o'zgarishi ta'sirini yumshatishga yordam beradi.",
            "verb",
            "/ˈmɪt.ɪ.ɡeɪt/",
            listOf("Alleviate", "Reduce"),
            listOf("Aggravate", "Worsen"),
            listOf("IELTS", "Environment")
        )
        addCard(
            setIeltsAcademic.id,
            "Inevitable",
            "Muqarrar, qochib bo'lmaydigan",
            "Certain to happen; unavoidable.",
            "Technological disruption is inevitable in modern industries.",
            "Zamonaviy sanoatda texnologik o'zgarishlar muqarrardir.",
            "adjective",
            "/ɪnˈev.ɪ.tə.bəl/",
            listOf("Unavoidable", "Certain"),
            listOf("Avoidable", "Uncertain"),
            listOf("IELTS", "Academic")
        )
        addCard(
            setIeltsAcademic.id,
            "Ubiquitous",
            "Hamma joyda uchraydigan",
            "Present, appearing, or found everywhere.",
            "Smartphones have become ubiquitous in daily life.",
            "Smartfonlar kundalik hayotda hamma joyda uchraydigan bo'lib qoldi.",
            "adjective",
            "/juːˈbɪk.wɪ.təs/",
            listOf("Omnipresent", "Pervasive"),
            listOf("Rare", "Scarce"),
            listOf("IELTS", "Band 8+")
        )

        // Essential Core Sample
        addCard(
            setEssentialSample.id,
            "Within",
            "Ichida, doirasida",
            "Inside or not further than an area or period of time.",
            "Results will be announced within two weeks.",
            "Natijalar ikki hafta ichida e'lon qilinadi.",
            "preposition",
            "/wɪˈðɪn/",
            listOf("Inside", "During"),
            listOf("Outside", "Beyond"),
            listOf("Core")
        )
        addCard(
            setEssentialSample.id,
            "Comprehend",
            "Tushunmoq, anglamoq",
            "To grasp mentally; understand completely.",
            "She could scarcely comprehend the scale of the achievement.",
            "U bu yutuqning ko'lamini zo'rg'a anglay oldi.",
            "verb",
            "/ˌkɒm.prɪˈhend/",
            listOf("Understand", "Grasp"),
            listOf("Misunderstand"),
            listOf("Reading")
        )
        addCard(
            setEssentialSample.id,
            "Persist",
            "Davom etmoq, qat'iyat ko'rsatmoq",
            "To continue firmly in an opinion or course of action despite difficulty.",
            "If you persist in practicing daily, your vocabulary will soar.",
            "Agar har kuni mashq qilishda davom etsangiz, so'z boyligingiz keskin oshadi.",
            "verb",
            "/pəˈsɪst/",
            listOf("Persevere", "Continue"),
            listOf("Quit", "Cease"),
            listOf("Core")
        )
        addCard(
            setEssentialSample.id,
            "Abundant",
            "Mo'l-ko'l, serob",
            "Existing or available in large quantities; plentiful.",
            "The valley is famous for its abundant harvests.",
            "Vodiy mo'l-ko'l hosillari bilan mashhur.",
            "adjective",
            "/əˈbʌn.dənt/",
            listOf("Plentiful", "Ample"),
            listOf("Scarce", "Meager"),
            listOf("Core")
        )
        addCard(
            setEssentialSample.id,
            "Resilient",
            "Chidamli, moslashuvchan",
            "Able to withstand or recover quickly from difficult conditions.",
            "Children are often remarkably resilient after setbacks.",
            "Bolalar ko'pincha qiyinchiliklardan keyin tez o'ziga keladi.",
            "adjective",
            "/rɪˈzɪl.i.ənt/",
            listOf("Tough", "Adaptable"),
            listOf("Fragile", "Vulnerable"),
            listOf("Core")
        )
        addCard(
            setEssentialSample.id,
            "Acquire",
            "Egallamoq, o'zlashtirmoq",
            "To learn or develop a skill, habit, or quality.",
            "Students acquire new words faster in meaningful context.",
            "Talabalar yangi so'zlarni mazmunli kontekstda tezroq o'zlashtiradi.",
            "verb",
            "/əˈkwaɪər/",
            listOf("Gain", "Obtain"),
            listOf("Lose", "Forfeit"),
            listOf("Core")
        )

        // Medical English
        addCard(
            setMedical.id,
            "Diagnosis",
            "Tashxis",
            "The identification of the nature of an illness by examination of symptoms.",
            "Early diagnosis improves recovery outcomes.",
            "Erta tashxis qo'yish sog'ayish natijalarini yaxshilaydi.",
            "noun",
            "/ˌdaɪ.əɡˈnəʊ.sɪs/",
            listOf("Assessment", "Identification"),
            emptyList(),
            listOf("Clinical Medicine")
        )
        addCard(
            setMedical.id,
            "Inflammation",
            "Yallig'lanish",
            "A localized physical condition in which part of the body becomes reddened and swollen.",
            "The medication reduces joint inflammation.",
            "Dori bo'g'imlardagi yallig'lanishni kamaytiradi.",
            "noun",
            "/ˌɪn.fləˈmeɪ.ʃən/",
            listOf("Swelling"),
            emptyList(),
            listOf("Pathology")
        )
        addCard(
            setMedical.id,
            "Cardiovascular",
            "Yurak-qon tomir tizimiga oid",
            "Relating to the heart and blood vessels.",
            "Regular aerobic exercise supports cardiovascular health.",
            "Muntazam aerobik mashqlar yurak-qon tomir salomatligini qo'llab-quvvatlaydi.",
            "adjective",
            "/ˌkɑː.di.əʊˈvæs.kjə.lər/",
            listOf("Circulatory"),
            emptyList(),
            listOf("Anatomy", "Physiology")
        )
        addCard(
            setMedical.id,
            "Dosage",
            "Doza, me'yor",
            "The size or frequency of a dose of a medicine or drug.",
            "Never exceed the prescribed daily dosage.",
            "Belgilangan kunlik dozadan hech qachon oshmang.",
            "noun",
            "/ˈdəʊ.sɪdʒ/",
            listOf("Dose", "Amount"),
            emptyList(),
            listOf("Pharmacology")
        )
        addCard(
            setMedical.id,
            "Prognosis",
            "Kasallik kechishi bashorati",
            "The likely course of a medical condition.",
            "With timely therapy, the patient's prognosis is favorable.",
            "O'z vaqtida davolash bilan bemorning ahvoli yaxshilanish bashorati ijobiy.",
            "noun",
            "/prɒɡˈnəʊ.sɪs/",
            listOf("Outlook", "Forecast"),
            emptyList(),
            listOf("Clinical Medicine")
        )
        addCard(
            setMedical.id,
            "Immune",
            "Immunitetga ega, himoyalangan",
            "Resistant to a particular infection or toxin.",
            "Vaccination helps the body become immune to the virus.",
            "Emlash organizmning virusga qarshi immunitetga ega bo'lishiga yordam beradi.",
            "adjective",
            "/ɪˈmjuːn/",
            listOf("Resistant", "Protected"),
            listOf("Susceptible"),
            listOf("Physiology")
        )

        // Phrasal Verbs
        addCard(
            setPhrasal.id,
            "Carry out",
            "Amalga oshirmoq, bajarmoq",
            "To conduct or perform a task, experiment, or plan.",
            "Scientists will carry out a clinical trial next month.",
            "Olimlar kelasi oy klinik sinov o'tkazadilar.",
            "phrasal verb",
            "/ˈkær.i aʊt/",
            listOf("Conduct", "Execute"),
            listOf("Abandon"),
            listOf("Phrasal Verbs")
        )
        addCard(
            setPhrasal.id,
            "Come across",
            "Tasodifan duch kelmoq",
            "To meet or find by chance.",
            "I came across an unfamiliar idiom while reading.",
            "Mutolaa paytida notanish iboraga duch keldim.",
            "phrasal verb",
            "/kʌm əˈkrɒs/",
            listOf("Encounter", "Stumble upon"),
            emptyList(),
            listOf("Phrasal Verbs")
        )
        addCard(
            setPhrasal.id,
            "Break the ice",
            "Muzni eritmoq, suhbatni boshlamoq",
            "To do or say something to relieve tension and get conversation going.",
            "A warm smile is a great way to break the ice.",
            "Samimiy tabassum suhbatni boshlashning ajoyib usulidir.",
            "idiom",
            "/breɪk ði aɪs/",
            listOf("Warm up"),
            emptyList(),
            listOf("Idioms")
        )
        addCard(
            setPhrasal.id,
            "Figure out",
            "Tushunib yetmoq, yechimini topmoq",
            "To solve a problem or discover the answer to something.",
            "It took hours to figure out the puzzle.",
            "Boshqotirmani yechish uchun bir necha soat vaqt ketdi.",
            "phrasal verb",
            "/ˈfɪɡ.ər aʊt/",
            listOf("Solve", "Determine"),
            emptyList(),
            listOf("Phrasal Verbs")
        )

        // Business English
        addCard(
            setBusiness.id,
            "Revenue",
            "Daromad, tushum",
            "Income generated from normal business operations.",
            "Annual revenue grew by 18 percent this quarter.",
            "Yillik daromad ushbu chorakda 18 foizga o'sdi.",
            "noun",
            "/ˈrev.ən.juː/",
            listOf("Income", "Turnover"),
            listOf("Expense", "Loss"),
            listOf("Business")
        )
        addCard(
            setBusiness.id,
            "Negotiate",
            "Muzokara olib bormoq",
            "To try to reach an agreement or compromise by discussion.",
            "Both teams met to negotiate the partnership terms.",
            "Ikkala jamoa hamkorlik shartlarini kelishish uchun uchrashdi.",
            "verb",
            "/nɪˈɡəʊ.ʃi.eɪt/",
            listOf("Bargain", "Discuss"),
            emptyList(),
            listOf("Business")
        )
        addCard(
            setBusiness.id,
            "Benchmark",
            "Mezon, namuna ko'rsatkich",
            "A standard or point of reference against which things may be compared.",
            "This study sets a new benchmark for quality.",
            "Ushbu tadqiqot sifat uchun yangi mezon belgilaydi.",
            "noun",
            "/ˈbentʃ.mɑːk/",
            listOf("Standard", "Criterion"),
            emptyList(),
            listOf("Business")
        )

        // IELTS Reading
        addCard(
            setAcademicReading.id,
            "Corroborate",
            "Tasdiqlamoq, dalil bilan quvvatlamoq",
            "To confirm or give support to a statement, theory, or finding.",
            "Recent fossils corroborate the archaeologist's hypothesis.",
            "Yangi topilgan qoldiqlar arxeologning farazini tasdiqlaydi.",
            "verb",
            "/kəˈrɒb.ə.reɪt/",
            listOf("Confirm", "Verify", "Substantiate"),
            listOf("Contradict", "Refute"),
            listOf("IELTS Reading")
        )
        addCard(
            setAcademicReading.id,
            "Discrepancy",
            "Nomuvofiqlik, tafovut",
            "A lack of compatibility or similarity between two or more facts.",
            "Auditors noticed a discrepancy in the financial report.",
            "Tekshiruvchilar moliyaviy hisobotda tafovut borligini payqashdi.",
            "noun",
            "/dɪˈskrep.ən.si/",
            listOf("Inconsistency", "Difference"),
            listOf("Consistency", "Agreement"),
            listOf("IELTS Reading")
        )
        addCard(
            setAcademicReading.id,
            "Empirical",
            "Tajribaga asoslangan",
            "Based on observation or experience rather than pure theory.",
            "The argument is backed by empirical evidence.",
            "Bu dalil tajribaga asoslangan ma'lumotlar bilan tasdiqlangan.",
            "adjective",
            "/ɪmˈpɪr.ɪ.kəl/",
            listOf("Experimental", "Observed"),
            listOf("Theoretical", "Hypothetical"),
            listOf("Academic")
        )

        return SeedBundle(
            folders = listOf(fIelts, fMedical, fCore),
            sets = listOf(
                setIeltsAcademic,
                setEssentialSample,
                setMedical,
                setPhrasal,
                setBusiness,
                setAcademicReading
            ),
            cards = cards
        )
    }
}
