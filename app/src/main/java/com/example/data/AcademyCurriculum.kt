package com.example.data

object AcademyCurriculum {

    val modules: List<AcademyModule> = listOf(
        AcademyModule(
            id = "spc_vision_01",
            trackKey = "academy",
            orderIndex = 1,
            durationMinutes = 6,
            xpReward = 150,
            title = "SKY Prosperity Club Vision & Global Ecosystem",
            subtitle = "How SPC unites global hospitality, curated travel, and practical business education across borders.",
            categoryLabel = "Foundation",
            keyTakeaways = listOf(
                "SPC bridges hospitality operators, wellness leaders, and families into one borderless global community.",
                "Every member participates in their native language so geography never limits collaboration.",
                "Sustainable prosperity blends ethical community building with real-world hospitality and learning."
            ),
            audioScriptSentences = listOf(
                "Welcome to the SKY Prosperity Club Business Academy.",
                "SKY Prosperity Club was created to unite international hospitality, curated wellness travel, and practical entrepreneurship in one welcoming global ecosystem.",
                "Whether you join from India, Vietnam, the Middle East, Europe, or the Americas, our mission is to ensure language and borders never slow down your growth.",
                "Inside the club, members explore real hospitality projects, collaborate on group travel itineraries, and build practical leadership skills together.",
                "By combining transparent member education with meaningful global relationships, every member can turn shared learning into lasting personal and community prosperity."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "What are the three core pillars connected by the SKY Prosperity Club ecosystem?",
                    options = listOf(
                        "Global hospitality, curated travel, and practical business education",
                        "Day trading, cryptocurrency mining, and gaming",
                        "Local-only retail stores with no international network",
                        "Hardware manufacturing and freight shipping"
                    ),
                    correctIndex = 0,
                    explanation = "SPC brings together international hospitality, curated wellness travel, and practical business education through its Academy."
                ),
                QuizQuestion(
                    prompt = "Why is native-language communication central to the SPC global community?",
                    options = listOf(
                        "To limit conversations to one country",
                        "So language barriers never prevent members from collaborating and learning worldwide",
                        "To replace travel experiences completely",
                        "Only for administrative announcements"
                    ),
                    correctIndex = 1,
                    explanation = "Real-time translation and local-language training let every member participate fully regardless of where they live."
                ),
                QuizQuestion(
                    prompt = "How does SPC approach long-term member prosperity?",
                    options = listOf(
                        "Through isolated individual competition",
                        "By combining transparent education, ethical leadership, and real-world hospitality & travel experiences",
                        "By skipping foundational business training",
                        "By discouraging cross-border collaboration"
                    ),
                    correctIndex = 1,
                    explanation = "SPC focuses on practical business skills, ethical leadership, and community-backed hospitality and travel."
                ),
                QuizQuestion(
                    prompt = "Who can benefit from the SPC Business Academy?",
                    options = listOf(
                        "Only licensed hotel architects",
                        "Members, entrepreneurs, and families building real-world leadership and hospitality literacy",
                        "Only residents of a single city",
                        "Only professional travel agents"
                    ),
                    correctIndex = 1,
                    explanation = "The Business Academy is designed for members and families worldwide who want practical business and leadership skills."
                )
            )
        ),
        AcademyModule(
            id = "spc_hospitality_02",
            trackKey = "hospitality",
            orderIndex = 2,
            durationMinutes = 8,
            xpReward = 200,
            title = "Global Hospitality & India-Vietnam Retreat Corridors",
            subtitle = "Evaluating destination partnerships, guest experience standards, and cross-border group itineraries.",
            categoryLabel = "Hospitality",
            keyTakeaways = listOf(
                "Cross-border corridors like India and Vietnam unlock high-growth coastal and cultural retreat experiences.",
                "Evaluating a hospitality project starts with guest demand, seasonal occupancy, and local operator quality.",
                "Curated group itineraries strengthen community bonds while supporting shared travel funds."
            ),
            audioScriptSentences = listOf(
                "In this session, we explore how SKY Prosperity Club designs international hospitality collaborations across thriving corridors such as India and Vietnam.",
                "Great hospitality begins with understanding what modern travelers and families truly value: warmth, cultural authenticity, restorative nature, and seamless logistics.",
                "When evaluating a real-world resort or retreat partnership, strong leaders look closely at location accessibility, seasonal travel flow, service quality, and transparent operational plans.",
                "Curated group trips allow club members to experience destinations together while learning firsthand how boutique resorts and wellness retreats operate.",
                "By connecting trusted local hosts with an international member network, hospitality becomes both an unforgettable journey and a resilient business foundation."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "Which key operational factors should members examine when evaluating a hospitality project?",
                    options = listOf(
                        "Only the color of the lobby furniture",
                        "Guest demand, location accessibility, seasonal occupancy, and local operator quality",
                        "Guessing revenue without an operational plan",
                        "Ignoring local cultural expectations"
                    ),
                    correctIndex = 1,
                    explanation = "Sound hospitality evaluation depends on real demand, accessibility, seasonal patterns, and dependable local management."
                ),
                QuizQuestion(
                    prompt = "How do cross-border corridors such as India and Vietnam strengthen the SPC community?",
                    options = listOf(
                        "They connect regional members with high-appeal coastal, wellness, and cultural retreat destinations",
                        "They restrict travel to domestic buses only",
                        "They remove the need for hospitality training",
                        "They prevent international guests from meeting"
                    ),
                    correctIndex = 0,
                    explanation = "Strategic cross-border corridors bridge emerging hospitality markets and offer enriching retreats for international members."
                ),
                QuizQuestion(
                    prompt = "What distinguishes a curated SPC group itinerary from a standard vacation booking?",
                    options = listOf(
                        "It has no schedule or local host",
                        "It blends destination immersion, community networking, and structured learning around hospitality",
                        "It excludes families and entrepreneurs",
                        "It forbids member discussions"
                    ),
                    correctIndex = 1,
                    explanation = "Curated SPC itineraries pair memorable travel with community networking and practical business insights."
                ),
                QuizQuestion(
                    prompt = "What is the cornerstone of memorable luxury and wellness hospitality?",
                    options = listOf(
                        "Warmth, cultural authenticity, and seamless guest care",
                        "Complex jargon and hidden fees",
                        "Rushing guests through crowded schedules",
                        "Avoiding local culinary and cultural traditions"
                    ),
                    correctIndex = 0,
                    explanation = "Lasting guest satisfaction is built on authentic warmth, cultural respect, and thoughtful operational care."
                )
            )
        ),
        AcademyModule(
            id = "spc_leadership_03",
            trackKey = "leadership",
            orderIndex = 3,
            durationMinutes = 7,
            xpReward = 200,
            title = "Ethical Leadership & Grassroots Community Building",
            subtitle = "Building trust-first international teams inspired by transparent mentorship and service leadership.",
            categoryLabel = "Leadership",
            keyTakeaways = listOf(
                "Trust is the highest currency in any direct-community or global membership organization.",
                "Effective leaders listen actively across cultures and mentor new members step by step.",
                "Clear expectations and ethical communication create long-term retention and pride."
            ),
            audioScriptSentences = listOf(
                "True leadership inside SKY Prosperity Club is measured not by titles, but by how many fellow members you help grow with clarity and confidence.",
                "Grassroots community building thrives when every conversation is anchored in honesty, realistic expectations, and genuine care for each member's goals.",
                "When welcoming a new member from another country, great leaders listen first, respect local customs, and guide them through the Business Academy at their own pace.",
                "Ethical selling and community advocacy never rely on pressure; instead, they share real value, transparent frameworks, and verifiable experiences.",
                "Consistent mentorship turns individual learners into confident ambassadors who elevate the entire global club."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "What is the most durable foundation for grassroots community leadership?",
                    options = listOf(
                        "High-pressure tactics and exaggerated promises",
                        "Honesty, active listening, transparent expectations, and consistent mentorship",
                        "Ignoring new members after they register",
                        "Working only with people who speak one language"
                    ),
                    correctIndex = 1,
                    explanation = "Trust-first mentorship and transparent expectations create healthy, lasting international communities."
                ),
                QuizQuestion(
                    prompt = "How should an SPC leader welcome a new member from a different country?",
                    options = listOf(
                        "Listen to their goals, respect their culture, and help them start in their native language",
                        "Require them to memorize complex documents overnight",
                        "Skip introductions and academy onboarding",
                        "Discourage them from asking questions in community channels"
                    ),
                    correctIndex = 0,
                    explanation = "Culturally respectful onboarding in the member's native language builds immediate belonging and confidence."
                ),
                QuizQuestion(
                    prompt = "What characterizes ethical community advocacy?",
                    options = listOf(
                        "Sharing transparent frameworks and real educational or hospitality value",
                        "Hiding key terms until after commitment",
                        "Comparing members unfairly",
                        "Promising guaranteed effortless outcomes"
                    ),
                    correctIndex = 0,
                    explanation = "Ethical advocacy emphasizes transparency, genuine value, and verifiable experiences."
                ),
                QuizQuestion(
                    prompt = "How do strong mentors help learners become future ambassadors?",
                    options = listOf(
                        "By withholding training materials",
                        "By guiding them consistently through learning milestones and encouraging peer support",
                        "By doing every quiz for them",
                        "By limiting communication to once a year"
                    ),
                    correctIndex = 1,
                    explanation = "Structured encouragement and milestone celebration empower members to lead others."
                )
            )
        ),
        AcademyModule(
            id = "spc_strategy_04",
            trackKey = "academy",
            orderIndex = 4,
            durationMinutes = 9,
            xpReward = 250,
            title = "Cross-Border Entrepreneurship & Smart Market Decisions",
            subtitle = "Reading operational plans, managing member travel goals, and making informed business choices.",
            categoryLabel = "Strategy",
            keyTakeaways = listOf(
                "Smart market decisions rely on clear budgets, realistic timelines, and verified operational milestones.",
                "Understanding cross-border currency, travel seasonality, and local regulations reduces avoidable risk.",
                "Structured family and community travel funds make international experiences predictable and joyful."
            ),
            audioScriptSentences = listOf(
                "Entrepreneurs who thrive internationally develop the habit of reading every business plan with calm curiosity and discipline.",
                "Before committing time or resources to any hospitality or travel initiative, ask three clear questions: who does this serve, how does it sustain operations, and what milestones confirm progress?",
                "Cross-border planning also means respecting local regulations, payment transparency, and seasonal travel economics across regions.",
                "Within families and member circles, purposeful travel planning turns aspirational international retreats into achievable yearly milestones.",
                "When every member understands both the vision and the operational numbers, the entire club grows stronger together."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "Which three questions anchor disciplined evaluation of a new business or hospitality initiative?",
                    options = listOf(
                        "Who it serves, how operations are sustained, and what milestones confirm progress",
                        "How flashy the logo looks, how fast it trends, and how loud the ads are",
                        "Whether competitors can be ignored completely",
                        "Only whether it is located in a capital city"
                    ),
                    correctIndex = 0,
                    explanation = "Clear customer value, sustainable operations, and verifiable milestones are the backbone of smart decisions."
                ),
                QuizQuestion(
                    prompt = "Why is understanding seasonality important in cross-border hospitality?",
                    options = listOf(
                        "Weather and holiday calendars directly affect occupancy, pricing, and retreat scheduling",
                        "Hotels operate identically every single week of the year",
                        "Flights cost the exact same in peak and off-peak months",
                        "Seasonality only matters in agriculture"
                    ),
                    correctIndex = 0,
                    explanation = "Planning around regional weather and travel seasons improves both guest experience and operational health."
                ),
                QuizQuestion(
                    prompt = "How does structured travel planning benefit member families?",
                    options = listOf(
                        "It makes international retreats predictable, budgeted, and stress-free",
                        "It prevents families from choosing destinations",
                        "It eliminates the need for passports",
                        "It delays trips indefinitely"
                    ),
                    correctIndex = 0,
                    explanation = "Clear planning transforms dream destinations into realistic, well-budgeted family milestones."
                ),
                QuizQuestion(
                    prompt = "What role does payment and operational transparency play in international ecosystems?",
                    options = listOf(
                        "It builds member confidence and aligns everyone on clear, verifiable terms",
                        "It slows down trust",
                        "It is optional in global partnerships",
                        "It only applies to airlines"
                    ),
                    correctIndex = 0,
                    explanation = "Transparent terms and verifiable milestones protect members and strengthen long-term trust."
                )
            )
        ),
        AcademyModule(
            id = "spc_wellness_05",
            trackKey = "wellness",
            orderIndex = 5,
            durationMinutes = 7,
            xpReward = 200,
            title = "Wellness Retreats & Conscious Luxury Hosting",
            subtitle = "Crafting restorative travel experiences that rejuvenate mind, body, and entrepreneurial clarity.",
            categoryLabel = "Wellness",
            keyTakeaways = listOf(
                "Modern luxury travelers increasingly prioritize holistic wellness, nature immersion, and authentic rest.",
                "Combining mindfulness sessions with peer masterminds creates transformative executive retreats.",
                "Sustainable local sourcing elevates both guest well-being and host community prosperity."
            ),
            audioScriptSentences = listOf(
                "Prosperity is incomplete without health, clarity, and meaningful rest.",
                "Across the world, wellness retreats are among the fastest-growing segments of international hospitality because busy entrepreneurs and families seek genuine renewal.",
                "Conscious luxury hosting blends serene coastal or mountain environments with nourishing local cuisine, mindful movement, and unhurried conversation.",
                "When SPC members gather at a wellness retreat, morning reflection seamlessly prepares the mind for creative business masterminds in the afternoon.",
                "Partnering with local wellness practitioners also ensures that every getaway uplifts the surrounding host community."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "Why are wellness retreats one of the fastest-growing sectors in global hospitality?",
                    options = listOf(
                        "Modern travelers and entrepreneurs seek restorative health, nature, and mental clarity alongside travel",
                        "Travelers prefer noisy, exhausting itineraries",
                        "Wellness retreats remove all food and hospitality services",
                        "They are only available during winter storms"
                    ),
                    correctIndex = 0,
                    explanation = "Today's global travelers value holistic renewal, authentic nature, and mindful experiences."
                ),
                QuizQuestion(
                    prompt = "How does combining wellness with executive peer masterminds benefit SPC members?",
                    options = listOf(
                        "Rested minds think more creatively and build deeper, more authentic partnerships",
                        "It replaces all business education",
                        "It prevents members from relaxing",
                        "It keeps members isolated in separate rooms"
                    ),
                    correctIndex = 0,
                    explanation = "Restorative environments unlock clearer thinking and stronger peer relationships."
                ),
                QuizQuestion(
                    prompt = "What is a core benefit of partnering with local wellness practitioners and growers?",
                    options = listOf(
                        "Authentic cultural quality for guests and positive economic uplift for host communities",
                        "Higher shipping waste from imported goods",
                        "Less connection to the destination",
                        "Shorter guest satisfaction"
                    ),
                    correctIndex = 0,
                    explanation = "Local sourcing and practitioners create authentic experiences while supporting local prosperity."
                ),
                QuizQuestion(
                    prompt = "What defines conscious luxury hosting?",
                    options = listOf(
                        "Thoughtful care, serene natural settings, nourishing cuisine, and respectful sustainability",
                        "Overcrowded schedules with zero downtime",
                        "Ignoring guest dietary or wellness preferences",
                        "Focusing exclusively on concrete city highways"
                    ),
                    correctIndex = 0,
                    explanation = "Conscious luxury unites refined comfort with wellness, authenticity, and sustainability."
                )
            )
        ),
        AcademyModule(
            id = "spc_networking_06",
            trackKey = "leadership",
            orderIndex = 6,
            durationMinutes = 6,
            xpReward = 200,
            title = "Borderless Communication & Multilingual Networking",
            subtitle = "Turning real-time translation into effortless cross-cultural friendships and global partnerships.",
            categoryLabel = "Communication",
            keyTakeaways = listOf(
                "Clear, concise sentences translate most accurately and warmly across global languages.",
                "Acknowledging a member's country and cultural greeting builds instant rapport.",
                "Real-time chat translation plus audio listening lets every voice participate equally in SPC."
            ),
            audioScriptSentences = listOf(
                "Imagine a single conversation where an entrepreneur in Mumbai, a resort host in Da Nang, a wellness coach in Dubai, and a family in Madrid collaborate effortlessly.",
                "With real-time translation built directly into SKY Prosperity Club, language is no longer a barrier — it is a bridge.",
                "To communicate powerfully across languages, write clearly, avoid confusing slang, and express appreciation warmly.",
                "When listening to audio lessons or translated messages, take a moment to acknowledge your peer's perspective and regional context.",
                "Mastery of cross-cultural communication unlocks friendships, travel companions, and business alliances across every continent."
            ),
            quizQuestions = listOf(
                QuizQuestion(
                    prompt = "What writing habit produces the clearest, warmest real-time translations across languages?",
                    options = listOf(
                        "Using clear, direct sentences and avoiding confusing local slang",
                        "Writing ambiguous abbreviations and heavy jargon",
                        "Typing long run-on paragraphs without punctuation",
                        "Only posting single letters"
                    ),
                    correctIndex = 0,
                    explanation = "Clear, well-structured sentences preserve tone and nuance accurately in every language."
                ),
                QuizQuestion(
                    prompt = "How can you build immediate rapport with an SPC member from another country?",
                    options = listOf(
                        "Greet them warmly, show curiosity about their region, and communicate with respect",
                        "Assume every country follows identical customs",
                        "Skip introductions and talk only about yourself",
                        "Ignore messages written in languages other than your own"
                    ),
                    correctIndex = 0,
                    explanation = "Warm cultural curiosity turns global introductions into lasting friendships and collaborations."
                ),
                QuizQuestion(
                    prompt = "How do SPC's live chat translation and audio tools empower global members?",
                    options = listOf(
                        "Every member can read, write, and listen in their native language on equal footing",
                        "They restrict chat to two languages",
                        "They disable quizzes for international members",
                        "They hide the sender's country"
                    ),
                    correctIndex = 0,
                    explanation = "Dynamic translation and native audio ensure every member participates equally across borders."
                ),
                QuizQuestion(
                    prompt = "What is the ultimate goal of borderless networking in SKY Prosperity Club?",
                    options = listOf(
                        "Creating trusted global friendships, shared learning, and purposeful hospitality partnerships",
                        "Collecting contacts without ever talking to them",
                        "Limiting growth to one timezone",
                        "Avoiding team collaboration"
                    ),
                    correctIndex = 0,
                    explanation = "Borderless networking turns diverse global perspectives into meaningful friendships and shared prosperity."
                )
            )
        )
    )

    fun findModule(moduleId: String): AcademyModule? = modules.firstOrNull { it.id == moduleId }
}
