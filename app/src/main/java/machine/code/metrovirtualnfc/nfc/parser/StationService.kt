package machine.code.metrovirtualnfc.nfc.parser

object StationService {

    private val STATIONS = mapOf(
        1 to "Uttara North",
        2 to "Uttara Center",
        3 to "Uttara South",
        4 to "Pallabi",
        5 to "Mirpur 11",
        6 to "Mirpur 10",
        7 to "Kazipara",
        8 to "Shewrapara",
        9 to "Agargaon",
        10 to "Bijoy Sarani",
        11 to "Farmgate",
        12 to "Karwan Bazar",
        13 to "Shahbagh",
        14 to "Dhaka University",
        15 to "Secretariat",
        16 to "Motijheel"
    )

    fun getStationName(code: Int): String {
        return STATIONS[code] ?: "Station #$code"
    }
}
