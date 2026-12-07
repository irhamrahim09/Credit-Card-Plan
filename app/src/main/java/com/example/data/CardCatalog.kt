package com.example.data

enum class CardNetwork(val displayName: String) {
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    AMEX("Amex"),
    DISCOVER("Discover")
}

data class CatalogCard(
    val catalogId: String,
    val name: String,
    val issuer: String,
    val network: CardNetwork,
    val category: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val supportsNpsl: Boolean = false,
    val reportingQuirk: String = "Reports balance on statement closing date"
) {
    val displayTitle: String
        get() = if (name.startsWith(issuer, ignoreCase = true) ||
            (issuer == "Amex" && name.startsWith("American Express", ignoreCase = true))
        ) {
            name
        } else {
            "$issuer $name"
        }
}

object CardCatalog {

    val issuers: List<String> = listOf(
        "Chase",
        "Amex",
        "Capital One",
        "Citi",
        "Discover",
        "Bank of America",
        "Wells Fargo",
        "U.S. Bank",
        "Apple",
        "Barclays",
        "Bilt"
    )

    val allCards: List<CatalogCard> = listOf(
        // --- CHASE (12 cards) ---
        CatalogCard(
            catalogId = "chase_sapphire_preferred",
            name = "Sapphire Preferred",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Travel Rewards",
            primaryColorHex = 0xFF0E3A7A,
            secondaryColorHex = 0xFF1E64C8,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_sapphire_reserve",
            name = "Sapphire Reserve",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Premium Travel",
            primaryColorHex = 0xFF0A1E40,
            secondaryColorHex = 0xFF1D438A,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_freedom_unlimited",
            name = "Freedom Unlimited",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Cash Back",
            primaryColorHex = 0xFF13448C,
            secondaryColorHex = 0xFF2878D0,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_freedom_flex",
            name = "Freedom Flex",
            issuer = "Chase",
            network = CardNetwork.MASTERCARD,
            category = "Rotating Cash Back",
            primaryColorHex = 0xFF173D7A,
            secondaryColorHex = 0xFF2C6EB8,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_freedom_rise",
            name = "Freedom Rise",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Starter Cash Back",
            primaryColorHex = 0xFF1C4E80,
            secondaryColorHex = 0xFF3A82B8,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_prime_visa",
            name = "Prime Visa",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Retail & Cash Back",
            primaryColorHex = 0xFF182436,
            secondaryColorHex = 0xFF2F4563,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_united_explorer",
            name = "United Explorer",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Airline",
            primaryColorHex = 0xFF0E2954,
            secondaryColorHex = 0xFF1D529E,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_united_quest",
            name = "United Quest",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Airline",
            primaryColorHex = 0xFF102542,
            secondaryColorHex = 0xFF2B4C7E,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_southwest_plus",
            name = "Southwest Rapid Rewards Plus",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Airline",
            primaryColorHex = 0xFF243B8A,
            secondaryColorHex = 0xFFC23A43,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_southwest_priority",
            name = "Southwest Rapid Rewards Priority",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Airline",
            primaryColorHex = 0xFF192B68,
            secondaryColorHex = 0xFFAD313B,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_marriott_boundless",
            name = "Marriott Bonvoy Boundless",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Hotel",
            primaryColorHex = 0xFF2B2233,
            secondaryColorHex = 0xFF6B3E52,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),
        CatalogCard(
            catalogId = "chase_world_of_hyatt",
            name = "World of Hyatt",
            issuer = "Chase",
            network = CardNetwork.VISA,
            category = "Hotel",
            primaryColorHex = 0xFF1C2331,
            secondaryColorHex = 0xFF42516B,
            reportingQuirk = "Reports on statement close & off-cycle when paid to $0"
        ),

        // --- AMERICAN EXPRESS (10 cards) ---
        CatalogCard(
            catalogId = "amex_platinum",
            name = "The Platinum Card",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Premium Travel",
            primaryColorHex = 0xFF5A6577,
            secondaryColorHex = 0xFF94A3B8,
            supportsNpsl = true,
            reportingQuirk = "NPSL charge card; typically excluded from revolving utilization"
        ),
        CatalogCard(
            catalogId = "amex_gold",
            name = "American Express Gold",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Dining & Groceries",
            primaryColorHex = 0xFF8C6A28,
            secondaryColorHex = 0xFFC9A04E,
            supportsNpsl = true,
            reportingQuirk = "NPSL charge card; typically excluded from revolving utilization"
        ),
        CatalogCard(
            catalogId = "amex_green",
            name = "American Express Green",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Travel & Transit",
            primaryColorHex = 0xFF14533C,
            secondaryColorHex = 0xFF288765,
            supportsNpsl = true,
            reportingQuirk = "NPSL charge card; typically excluded from revolving utilization"
        ),
        CatalogCard(
            catalogId = "amex_blue_cash_everyday",
            name = "Blue Cash Everyday",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Cash Back",
            primaryColorHex = 0xFF0D4E8B,
            secondaryColorHex = 0xFF2786D8,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_blue_cash_preferred",
            name = "Blue Cash Preferred",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Groceries & Cash Back",
            primaryColorHex = 0xFF0A3A6E,
            secondaryColorHex = 0xFF1F6BB8,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_everyday",
            name = "Amex EveryDay",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Points",
            primaryColorHex = 0xFF1A5D96,
            secondaryColorHex = 0xFF4CA2E0,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_delta_gold",
            name = "Delta SkyMiles Gold",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Airline",
            primaryColorHex = 0xFF1A254B,
            secondaryColorHex = 0xFF7D273B,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_delta_platinum",
            name = "Delta SkyMiles Platinum",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Airline",
            primaryColorHex = 0xFF26334D,
            secondaryColorHex = 0xFF566B8F,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_hilton_surpass",
            name = "Hilton Honors Surpass",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Hotel",
            primaryColorHex = 0xFF173A5E,
            secondaryColorHex = 0xFF316E9E,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),
        CatalogCard(
            catalogId = "amex_hilton_aspire",
            name = "Hilton Honors Aspire",
            issuer = "Amex",
            network = CardNetwork.AMEX,
            category = "Luxury Hotel",
            primaryColorHex = 0xFF1E2433,
            secondaryColorHex = 0xFF4B5570,
            reportingQuirk = "Reports statement balance ~3 days after statement close"
        ),

        // --- CAPITAL ONE (8 cards) ---
        CatalogCard(
            catalogId = "cap1_venture_x",
            name = "Venture X Rewards",
            issuer = "Capital One",
            network = CardNetwork.VISA,
            category = "Premium Travel",
            primaryColorHex = 0xFF101828,
            secondaryColorHex = 0xFF2C3E5E,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_venture",
            name = "Venture Rewards",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Travel Rewards",
            primaryColorHex = 0xFF162B4D,
            secondaryColorHex = 0xFF2E548A,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_venture_one",
            name = "VentureOne Rewards",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "No-Fee Travel",
            primaryColorHex = 0xFF1E3E66,
            secondaryColorHex = 0xFF4072A8,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_savor",
            name = "Savor Cash Rewards",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Dining & Entertainment",
            primaryColorHex = 0xFF6E351B,
            secondaryColorHex = 0xFFB86336,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_quicksilver",
            name = "Quicksilver Cash Rewards",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Flat Cash Back",
            primaryColorHex = 0xFF334155,
            secondaryColorHex = 0xFF64748B,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_quicksilver_one",
            name = "QuicksilverOne",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Credit Building",
            primaryColorHex = 0xFF293548,
            secondaryColorHex = 0xFF52647D,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_platinum",
            name = "Capital One Platinum",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Credit Building",
            primaryColorHex = 0xFF1F2937,
            secondaryColorHex = 0xFF4B5563,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),
        CatalogCard(
            catalogId = "cap1_platinum_secured",
            name = "Platinum Secured",
            issuer = "Capital One",
            network = CardNetwork.MASTERCARD,
            category = "Secured",
            primaryColorHex = 0xFF253242,
            secondaryColorHex = 0xFF4A607A,
            reportingQuirk = "Reports balance strictly on statement closing date"
        ),

        // --- CITI (8 cards) ---
        CatalogCard(
            catalogId = "citi_double_cash",
            name = "Citi Double Cash",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "2% Cash Back",
            primaryColorHex = 0xFF0E4D3B,
            secondaryColorHex = 0xFF1F876A,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_custom_cash",
            name = "Citi Custom Cash",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "5% Top Category",
            primaryColorHex = 0xFF123E7A,
            secondaryColorHex = 0xFF2970C9,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_strata_premier",
            name = "Citi Strata Premier",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "Travel & Dining",
            primaryColorHex = 0xFF172B4D,
            secondaryColorHex = 0xFF335C99,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_rewards_plus",
            name = "Citi Rewards+",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "Everyday Points",
            primaryColorHex = 0xFF1D4E89,
            secondaryColorHex = 0xFF3F84C8,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_diamond_preferred",
            name = "Citi Diamond Preferred",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "0% Intro APR",
            primaryColorHex = 0xFF2C3E50,
            secondaryColorHex = 0xFF5D7690,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_simplicity",
            name = "Citi Simplicity",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "Balance Transfer",
            primaryColorHex = 0xFF1E4266,
            secondaryColorHex = 0xFF427AA8,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_costco_anywhere",
            name = "Costco Anywhere Visa",
            issuer = "Citi",
            network = CardNetwork.VISA,
            category = "Gas & Warehouse",
            primaryColorHex = 0xFF3A4352,
            secondaryColorHex = 0xFF7B2834,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "citi_aa_platinum_select",
            name = "AAdvantage Platinum Select",
            issuer = "Citi",
            network = CardNetwork.MASTERCARD,
            category = "Airline",
            primaryColorHex = 0xFF1D3557,
            secondaryColorHex = 0xFF457B9D,
            reportingQuirk = "Reports balance on statement closing date"
        ),

        // --- DISCOVER (5 cards) ---
        CatalogCard(
            catalogId = "discover_it_cash_back",
            name = "Discover it Cash Back",
            issuer = "Discover",
            network = CardNetwork.DISCOVER,
            category = "5% Rotating Cash Back",
            primaryColorHex = 0xFF9A3412,
            secondaryColorHex = 0xFFEA580C,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "discover_it_chrome",
            name = "Discover it Chrome",
            issuer = "Discover",
            network = CardNetwork.DISCOVER,
            category = "Gas & Dining",
            primaryColorHex = 0xFF475569,
            secondaryColorHex = 0xFF94A3B8,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "discover_it_miles",
            name = "Discover it Miles",
            issuer = "Discover",
            network = CardNetwork.DISCOVER,
            category = "Travel Miles",
            primaryColorHex = 0xFF1E3A5F,
            secondaryColorHex = 0xFF3B6E9C,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "discover_it_student",
            name = "Discover it Student Cash Back",
            issuer = "Discover",
            network = CardNetwork.DISCOVER,
            category = "Student",
            primaryColorHex = 0xFF0F5132,
            secondaryColorHex = 0xFF288A5B,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "discover_it_secured",
            name = "Discover it Secured",
            issuer = "Discover",
            network = CardNetwork.DISCOVER,
            category = "Secured",
            primaryColorHex = 0xFF334155,
            secondaryColorHex = 0xFFEA580C,
            reportingQuirk = "Reports balance on statement closing date"
        ),

        // --- BANK OF AMERICA (6 cards) ---
        CatalogCard(
            catalogId = "bofa_customized_cash",
            name = "Customized Cash Rewards",
            issuer = "Bank of America",
            network = CardNetwork.VISA,
            category = "3% Choice Category",
            primaryColorHex = 0xFF8C1D2D,
            secondaryColorHex = 0xFFC93448,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "bofa_unlimited_cash",
            name = "Unlimited Cash Rewards",
            issuer = "Bank of America",
            network = CardNetwork.VISA,
            category = "Flat Cash Back",
            primaryColorHex = 0xFF6B1E2E,
            secondaryColorHex = 0xFFA83248,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "bofa_travel_rewards",
            name = "Travel Rewards",
            issuer = "Bank of America",
            network = CardNetwork.VISA,
            category = "No-Fee Travel",
            primaryColorHex = 0xFF163B6B,
            secondaryColorHex = 0xFF2D65AD,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "bofa_premium_rewards",
            name = "Premium Rewards",
            issuer = "Bank of America",
            network = CardNetwork.VISA,
            category = "Travel & Dining",
            primaryColorHex = 0xFF1B2A4A,
            secondaryColorHex = 0xFF425B8C,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "bofa_bankamericard",
            name = "BankAmericard",
            issuer = "Bank of America",
            network = CardNetwork.MASTERCARD,
            category = "0% Intro APR",
            primaryColorHex = 0xFF243B55,
            secondaryColorHex = 0xFF486B91,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "bofa_alaska_airlines",
            name = "Alaska Airlines Visa Signature",
            issuer = "Bank of America",
            network = CardNetwork.VISA,
            category = "Airline",
            primaryColorHex = 0xFF0A324D,
            secondaryColorHex = 0xFF1C6B7E,
            reportingQuirk = "Reports balance on statement closing date"
        ),

        // --- WELLS FARGO (6 cards) ---
        CatalogCard(
            catalogId = "wf_active_cash",
            name = "Active Cash",
            issuer = "Wells Fargo",
            network = CardNetwork.VISA,
            category = "2% Cash Back",
            primaryColorHex = 0xFF7A1C1C,
            secondaryColorHex = 0xFFC53B3B,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "wf_autograph",
            name = "Autograph",
            issuer = "Wells Fargo",
            network = CardNetwork.VISA,
            category = "3x Travel & Dining",
            primaryColorHex = 0xFF2E1E3B,
            secondaryColorHex = 0xFF6B3E7A,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "wf_autograph_journey",
            name = "Autograph Journey",
            issuer = "Wells Fargo",
            network = CardNetwork.VISA,
            category = "Travel Rewards",
            primaryColorHex = 0xFF1B1F3B,
            secondaryColorHex = 0xFF4E4B8C,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "wf_reflect",
            name = "Wells Fargo Reflect",
            issuer = "Wells Fargo",
            network = CardNetwork.VISA,
            category = "0% Intro APR",
            primaryColorHex = 0xFF3B2235,
            secondaryColorHex = 0xFF7D466D,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "wf_attune",
            name = "Wells Fargo Attune",
            issuer = "Wells Fargo",
            network = CardNetwork.MASTERCARD,
            category = "4% Lifestyle",
            primaryColorHex = 0xFF14453D,
            secondaryColorHex = 0xFF2B7A6C,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "wf_one_key",
            name = "One Key Card",
            issuer = "Wells Fargo",
            network = CardNetwork.MASTERCARD,
            category = "Travel Portal",
            primaryColorHex = 0xFF162B54,
            secondaryColorHex = 0xFF2F5AA8,
            reportingQuirk = "Reports balance on statement closing date"
        ),

        // --- U.S. BANK (6 cards) ---
        CatalogCard(
            catalogId = "usbank_cash_plus",
            name = "U.S. Bank Cash+",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "5% Choice Categories",
            primaryColorHex = 0xFF142A5E,
            secondaryColorHex = 0xFF2D52A8,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),
        CatalogCard(
            catalogId = "usbank_altitude_go",
            name = "Altitude Go",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "4x Dining",
            primaryColorHex = 0xFF1B365D,
            secondaryColorHex = 0xFF3E6BA3,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),
        CatalogCard(
            catalogId = "usbank_altitude_connect",
            name = "Altitude Connect",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "Travel & Gas",
            primaryColorHex = 0xFF18294A,
            secondaryColorHex = 0xFF3E5A8A,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),
        CatalogCard(
            catalogId = "usbank_smartly",
            name = "U.S. Bank Smartly Visa",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "Flat Cash Back",
            primaryColorHex = 0xFF12305C,
            secondaryColorHex = 0xFF275EA8,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),
        CatalogCard(
            catalogId = "usbank_shopper_cash",
            name = "Shopper Cash Rewards",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "6% Retailers",
            primaryColorHex = 0xFF25324E,
            secondaryColorHex = 0xFF536996,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),
        CatalogCard(
            catalogId = "usbank_visa_platinum",
            name = "U.S. Bank Shield / Platinum",
            issuer = "U.S. Bank",
            network = CardNetwork.VISA,
            category = "0% Intro APR",
            primaryColorHex = 0xFF2C3A4E,
            secondaryColorHex = 0xFF5E718C,
            reportingQuirk = "Reports balance on the last business day of the month"
        ),

        // --- APPLE / GOLDMAN SACHS (1 card) ---
        CatalogCard(
            catalogId = "apple_card",
            name = "Apple Card",
            issuer = "Apple",
            network = CardNetwork.MASTERCARD,
            category = "Daily Cash",
            primaryColorHex = 0xFF475569,
            secondaryColorHex = 0xFF94A3B8,
            reportingQuirk = "Statement always closes on the last day of the month"
        ),

        // --- BARCLAYS (5 cards) ---
        CatalogCard(
            catalogId = "barclays_aadvantage_aviator_red",
            name = "AAdvantage Aviator Red",
            issuer = "Barclays",
            network = CardNetwork.MASTERCARD,
            category = "Airline",
            primaryColorHex = 0xFF7A1D2B,
            secondaryColorHex = 0xFFB83549,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "barclays_jetblue_plus",
            name = "JetBlue Plus Card",
            issuer = "Barclays",
            network = CardNetwork.MASTERCARD,
            category = "Airline",
            primaryColorHex = 0xFF0B2D6B,
            secondaryColorHex = 0xFF1F5EC2,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "barclays_wyndham_earner_plus",
            name = "Wyndham Rewards Earner Plus",
            issuer = "Barclays",
            network = CardNetwork.VISA,
            category = "Hotel",
            primaryColorHex = 0xFF0E477A,
            secondaryColorHex = 0xFF2980C9,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "barclays_hawaiian_airlines",
            name = "Hawaiian Airlines World Elite",
            issuer = "Barclays",
            network = CardNetwork.MASTERCARD,
            category = "Airline",
            primaryColorHex = 0xFF4A1D5E,
            secondaryColorHex = 0xFF8C3B9E,
            reportingQuirk = "Reports balance on statement closing date"
        ),
        CatalogCard(
            catalogId = "barclays_view",
            name = "Barclays View Mastercard",
            issuer = "Barclays",
            network = CardNetwork.MASTERCARD,
            category = "Dining & Streaming",
            primaryColorHex = 0xFF0C4A6E,
            secondaryColorHex = 0xFF0284C7,
            reportingQuirk = "Reports balance on statement closing date"
        ),

        // --- BILT (1 card) ---
        CatalogCard(
            catalogId = "bilt_mastercard",
            name = "Bilt Mastercard",
            issuer = "Bilt",
            network = CardNetwork.MASTERCARD,
            category = "Rent & Travel Points",
            primaryColorHex = 0xFF111827,
            secondaryColorHex = 0xFF374151,
            reportingQuirk = "Reports balance on statement closing date"
        )
    )

    private val catalogById: Map<String, CatalogCard> = allCards.associateBy { it.catalogId }

    fun findById(catalogId: String): CatalogCard =
        catalogById[catalogId] ?: allCards.first()

    fun filter(query: String, issuerFilter: String?): List<CatalogCard> {
        val normalizedQuery = query.trim().lowercase()
        return allCards.filter { card ->
            val matchesIssuer = issuerFilter.isNullOrBlank() || card.issuer.equals(issuerFilter, ignoreCase = true)
            val matchesQuery = normalizedQuery.isEmpty() ||
                card.name.lowercase().contains(normalizedQuery) ||
                card.issuer.lowercase().contains(normalizedQuery) ||
                card.category.lowercase().contains(normalizedQuery) ||
                card.network.displayName.lowercase().contains(normalizedQuery)
            matchesIssuer && matchesQuery
        }
    }
}
