package com.example.plugins

enum class FuelType(val label: String) {
    PETROL("Petrol / Gasoline"),
    DIESEL("Diesel"),
    HYBRID("Hybrid (HEV / PHEV)"),
    CNG("CNG / Bi-Fuel"),
    EV("Battery Electric")
}

enum class TransmissionType(val label: String) {
    MANUAL("Manual (MT)"),
    AUTOMATIC("Automatic (AT)"),
    CVT("CVT"),
    DCT("Dual-Clutch (DCT / DSG)"),
    AMT("Automated Manual (AMT)")
}

enum class MarketRegion(val label: String) {
    INDIA("India (BS4 / BS6)"),
    GLOBAL("Global / International"),
    ASIA_PACIFIC("Asia-Pacific / ASEAN"),
    EUROPE("Europe (EOBD)"),
    NORTH_AMERICA("North America (OBD-II)"),
    JAPAN("Japan (JOBD)"),
    MIDDLE_EAST("Middle East (GCC)")
}

data class VehicleProfileSpec(
    val manufacturer: String,
    val popularModels: List<String>,
    val defaultProtocolNote: String,
    val wmiPrefixes: List<String>,
    val oemSecurityNote: String
)

object VehicleCompatibilityCatalog {
    val MANUFACTURERS: List<VehicleProfileSpec> = listOf(
        VehicleProfileSpec(
            "Suzuki",
            listOf("Swift", "Baleno", "Brezza", "Dzire", "Ertiga", "Grand Vitara", "Jimny", "Alto K10", "WagonR"),
            "ISO 15765-4 CAN 11-bit 500kbps (2008+)",
            listOf("MA3", "MBH", "JS2", "JSA", "TSM"),
            "Standard OBD-II supported; Suzuki SDT-II / KWP-CAN body modules require OEM security access."
        ),
        VehicleProfileSpec(
            "Toyota",
            listOf("Innova Crysta", "Fortuner", "Corolla", "Camry", "Hilux", "Glanza", "Urban Cruiser Hyryder", "RAV4"),
            "ISO 15765-4 CAN 11-bit 500kbps",
            listOf("JTD", "JTE", "JTK", "MBJ", "MHF", "4T1", "5TD"),
            "Standard Powertrain OBD-II supported; Techstream GTS security access needed for immobilizer/active tests."
        ),
        VehicleProfileSpec(
            "Nissan",
            listOf("Magnite", "Kicks", "X-Trail", "Qashqai", "Altima", "Navara", "Sunny"),
            "ISO 15765-4 CAN 11-bit 500kbps",
            listOf("JN1", "JN8", "MDH", "1N4", "3N1"),
            "Standard OBD-II supported; Consult-III+ security keys required for BCM/CVT relearns."
        ),
        VehicleProfileSpec(
            "Mitsubishi",
            listOf("Pajero Sport", "Outlander", "Lancer", "Triton / L200", "Xpander", "Montero"),
            "ISO 15765-4 CAN / ISO 14230 KWP2000",
            listOf("JA3", "JA4", "JMB", "MMB"),
            "Standard OBD-II supported; MUT-III coding requires OEM seed-key."
        ),
        VehicleProfileSpec(
            "Honda",
            listOf("City", "Civic", "Amaze", "Elevate", "CR-V", "Jazz", "Accord"),
            "ISO 15765-4 CAN 11-bit/29-bit 500kbps",
            listOf("MAK", "JHM", "1HG", "2HG", "MRH"),
            "Standard OBD-II supported; Honda HDS/i-HDS required for EPB/EPS/immobilizer programming."
        ),
        VehicleProfileSpec(
            "Hyundai",
            listOf("Creta", "i20", "Venue", "Verna", "Tucson", "Alcazar", "Elantra", "Santa Fe"),
            "ISO 15765-4 CAN 11-bit 500kbps",
            listOf("MAL", "KMH", "5NP", "KM8"),
            "Standard OBD-II supported; GDS/KDS SGW security gateway required on newer models."
        ),
        VehicleProfileSpec(
            "Kia",
            listOf("Seltos", "Sonet", "Carens", "Carnival", "Sportage", "EV6"),
            "ISO 15765-4 CAN 11-bit 500kbps",
            listOf("MZB", "KNA", "KND", "5XY"),
            "Standard OBD-II supported; Kia KDS SGW authentication required for active bi-directional tests."
        ),
        VehicleProfileSpec(
            "Mazda",
            listOf("Mazda3", "CX-5", "CX-30", "CX-9", "MX-5", "BT-50"),
            "ISO 15765-4 CAN 11-bit 500kbps (MS-CAN/HS-CAN)",
            listOf("JM1", "JMZ", "3MZ"),
            "HS-CAN powertrain supported; MS-CAN modules require dual-bus adapter & MDARS authorization."
        ),
        VehicleProfileSpec(
            "Ford",
            listOf("Endeavour / Everest", "EcoSport", "Figo", "Ranger", "F-150", "Mustang", "Focus"),
            "ISO 15765-4 CAN (HS-CAN + MS-CAN)",
            listOf("MAJ", "1FA", "1FT", "WF0", "6FP"),
            "HS-CAN Powertrain supported; FDRS / PATS security functions require Ford dealer authorization."
        ),
        VehicleProfileSpec(
            "Chevrolet",
            listOf("Beat", "Cruze", "Trailblazer", "Tavera", "Spark", "Silverado", "Malibu"),
            "ISO 15765-4 CAN / GMLAN SW-CAN",
            listOf("MA6", "1G1", "KL1", "3G1"),
            "Standard OBD-II supported; GDS2 / SPS2 required for module configuration."
        ),
        VehicleProfileSpec(
            "BMW",
            listOf("3 Series", "5 Series", "X1", "X3", "X5", "7 Series"),
            "ISO 15765-4 CAN / DoIP (F/G-Series)",
            listOf("WBA", "WBS", "WBY", "5UX"),
            "Standard OBD-II supported; ISTA / ENET signed FSC & security access required for coding."
        ),
        VehicleProfileSpec(
            "Mercedes-Benz",
            listOf("C-Class", "E-Class", "GLA", "GLC", "GLE", "Sprinter"),
            "ISO 15765-4 CAN / UDS / DoIP",
            listOf("WDD", "W1K", "WDB", "4JG"),
            "Standard OBD-II supported; XENTRY / ZenZefi certificates required on newer Secure Onboard Diag."
        ),
        VehicleProfileSpec(
            "Volkswagen",
            listOf("Polo", "Vento", "Virtus", "Taigun", "Tiguan", "Golf", "Passat"),
            "ISO 15765-4 CAN / UDS / TP2.0",
            listOf("MEX", "WVW", "WV1", "3VW"),
            "Standard OBD-II supported; SFD (Vehicle Diagnostic Protection) requires VAG token for adaptations."
        ),
        VehicleProfileSpec(
            "Audi",
            listOf("A4", "A6", "Q3", "Q5", "Q7", "e-tron"),
            "ISO 15765-4 CAN / UDS / DoIP",
            listOf("WAU", "WA1", "TRU"),
            "Standard OBD-II supported; ODIS / SFD2 security token required for protected adaptations."
        )
    )

    private val customManufacturers = mutableListOf<VehicleProfileSpec>()

    fun registerPluginManufacturer(spec: VehicleProfileSpec) {
        if (MANUFACTURERS.none { it.manufacturer.equals(spec.manufacturer, ignoreCase = true) } &&
            customManufacturers.none { it.manufacturer.equals(spec.manufacturer, ignoreCase = true) }
        ) {
            customManufacturers += spec
        }
    }

    fun allManufacturers(): List<VehicleProfileSpec> = MANUFACTURERS + customManufacturers

    fun decodeVinInfo(vin: String): Pair<String?, Int?> {
        val clean = vin.trim().uppercase()
        if (clean.length < 10) return null to null
        val wmi = clean.take(3)
        val matchedMfg = allManufacturers().firstOrNull { spec ->
            spec.wmiPrefixes.any { wmi.startsWith(it) }
        }?.manufacturer
        val yearChar = clean[9]
        val yearMap = mapOf(
            'A' to 2010, 'B' to 2011, 'C' to 2012, 'D' to 2013, 'E' to 2014,
            'F' to 2015, 'G' to 2016, 'H' to 2017, 'J' to 2018, 'K' to 2019,
            'L' to 2020, 'M' to 2021, 'N' to 2022, 'P' to 2023, 'R' to 2024,
            'S' to 2025, 'T' to 2026
        )
        return matchedMfg to yearMap[yearChar]
    }
}
