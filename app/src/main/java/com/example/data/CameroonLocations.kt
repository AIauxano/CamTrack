package com.example.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CameroonHub(
    val id: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lng: Double,
    val code: String,
    val popularQuarters: List<String>
)

data class RoutePoint(
    val label: String,
    val lat: Double,
    val lng: Double
)

object CameroonLocations {

    val hubs: List<CameroonHub> = listOf(
        CameroonHub(
            id = "douala",
            name = "Douala",
            region = "Littoral",
            lat = 4.0511,
            lng = 9.7679,
            code = "DLA",
            popularQuarters = listOf("Akwa", "Mboppi", "Bonapriso", "Bonabéri", "Makepe", "Ndokoti", "Logbaba")
        ),
        CameroonHub(
            id = "yaounde",
            name = "Yaoundé",
            region = "Centre",
            lat = 3.8480,
            lng = 11.5021,
            code = "YAO",
            popularQuarters = listOf("Marché Central", "Mokolo", "Bastos", "Mvan", "Biyem-Assi", "Nlongkak", "Odza")
        ),
        CameroonHub(
            id = "bafoussam",
            name = "Bafoussam",
            region = "West",
            lat = 5.4778,
            lng = 10.4176,
            code = "BFX",
            popularQuarters = listOf("Marché A", "Tamdja", "Djeleng", "Banengo", "Kamkop")
        ),
        CameroonHub(
            id = "bamenda",
            name = "Bamenda",
            region = "North-West",
            lat = 5.9631,
            lng = 10.1591,
            code = "BMD",
            popularQuarters = listOf("Commercial Ave", "Nkwen", "Up Station", "Mile 4", "Bambili")
        ),
        CameroonHub(
            id = "buea",
            name = "Buea",
            region = "South-West",
            lat = 4.1550,
            lng = 9.2432,
            code = "BUE",
            popularQuarters = listOf("Molyko", "Bonduma", "Great Soppo", "Mile 17", "Buea Town")
        ),
        CameroonHub(
            id = "limbe",
            name = "Limbe",
            region = "South-West",
            lat = 4.0186,
            lng = 9.2043,
            code = "LBE",
            popularQuarters = listOf("Down Beach", "Half Mile", "Mile 4", "Bota", "New Town")
        ),
        CameroonHub(
            id = "kribi",
            name = "Kribi",
            region = "South",
            lat = 2.9373,
            lng = 9.9077,
            code = "KBI",
            popularQuarters = listOf("Centre Ville", "Ngoye", "Dombe", "Mboa Manga", "Grand Batanga")
        ),
        CameroonHub(
            id = "edea",
            name = "Edéa",
            region = "Littoral",
            lat = 3.8000,
            lng = 10.1333,
            code = "EDA",
            popularQuarters = listOf("Gare Routière", "Pongo", "Beon", "Amour")
        ),
        CameroonHub(
            id = "dschang",
            name = "Dschang",
            region = "West",
            lat = 5.4440,
            lng = 10.0533,
            code = "DSC",
            popularQuarters = listOf("Foto", "Paid Ground", "Foréké", "Campus")
        ),
        CameroonHub(
            id = "kumba",
            name = "Kumba",
            region = "South-West",
            lat = 4.6363,
            lng = 9.4469,
            code = "KBA",
            popularQuarters = listOf("Fiango", "Kumba Town", "Kosala", "Three Corners")
        ),
        CameroonHub(
            id = "nkongsamba",
            name = "Nkongsamba",
            region = "Littoral",
            lat = 4.9547,
            lng = 9.9404,
            code = "NKS",
            popularQuarters = listOf("Eboumbeng", "Quartier 5", "Marché Central")
        ),
        CameroonHub(
            id = "ebolowa",
            name = "Ebolowa",
            region = "South",
            lat = 2.9000,
            lng = 11.1500,
            code = "EBW",
            popularQuarters = listOf("Nko'ovos", "New Bell", "Mekalat", "Elat")
        ),
        CameroonHub(
            id = "bertoua",
            name = "Bertoua",
            region = "East",
            lat = 4.5773,
            lng = 13.6846,
            code = "BTA",
            popularQuarters = listOf("Mokolo 1", "Enia", "Kano", "Tigaza")
        ),
        CameroonHub(
            id = "ngaoundere",
            name = "Ngaoundéré",
            region = "Adamawa",
            lat = 7.3167,
            lng = 13.5833,
            code = "NGE",
            popularQuarters = listOf("Baladji", "Mardock", "Dang", "Gare Ferroviaire")
        ),
        CameroonHub(
            id = "garoua",
            name = "Garoua",
            region = "North",
            lat = 9.3014,
            lng = 13.3977,
            code = "GOU",
            popularQuarters = listOf("Roumdé Adjia", "Marouaré", "Yelwa", "Plateau")
        ),
        CameroonHub(
            id = "maroua",
            name = "Maroua",
            region = "Far North",
            lat = 10.5956,
            lng = 14.3247,
            code = "MVR",
            popularQuarters = listOf("Domayo", "Palar", "Dougoï", "Kakataré")
        )
    )

    val carriers: List<String> = listOf(
        "Moto Express",
        "Général Express",
        "Finexs Voyages",
        "Touristique Express",
        "Musango Bus",
        "Buca Voyages",
        "Vendor Direct"
    )

    val paymentMethods: List<String> = listOf(
        "MTN MoMo Paid",
        "Orange Money Paid",
        "Cash on Delivery"
    )

    // Geographic outline of Cameroon (approximate border polygon, lat/lng pairs)
    val cameroonOutline: List<Pair<Double, Double>> = listOf(
        1.65 to 9.82,
        2.25 to 9.84,
        3.25 to 9.91,
        3.95 to 9.48,
        4.02 to 9.15,
        4.45 to 8.65,
        5.05 to 8.92,
        6.15 to 9.40,
        6.90 to 10.10,
        7.55 to 11.40,
        8.60 to 12.15,
        9.45 to 12.90,
        10.30 to 13.45,
        11.20 to 13.95,
        12.10 to 14.55,
        12.95 to 14.65,
        12.50 to 15.05,
        11.15 to 15.10,
        10.05 to 15.55,
        8.90 to 15.25,
        7.60 to 15.55,
        6.50 to 14.60,
        5.20 to 14.60,
        4.20 to 15.05,
        3.00 to 16.05,
        2.10 to 16.10,
        2.15 to 14.50,
        2.18 to 13.00,
        2.20 to 11.50,
        2.18 to 10.30,
        1.65 to 9.82
    )

    // Major Cameroon national highway corridors drawn on the base map
    val nationalHighways: List<List<String>> = listOf(
        listOf("limbe", "buea", "douala", "edea", "yaounde"),
        listOf("douala", "nkongsamba", "bafoussam", "bamenda"),
        listOf("bafoussam", "dschang"),
        listOf("buea", "kumba"),
        listOf("edea", "kribi"),
        listOf("yaounde", "ebolowa"),
        listOf("yaounde", "bafoussam"),
        listOf("yaounde", "bertoua", "ngaoundere", "garoua", "maroua")
    )

    fun findHubByName(name: String): CameroonHub {
        return hubs.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: hubs.first()
    }

    fun findHubById(id: String): CameroonHub? = hubs.firstOrNull { it.id == id }

    /**
     * Builds a realistic waypoint route between two Cameroon cities along real corridors
     * (e.g., Douala -> Edéa -> Yaoundé, or Douala -> Nkongsamba -> Bafoussam -> Bamenda).
     */
    fun buildRouteWaypoints(
        originCity: String,
        originLat: Double,
        originLng: Double,
        destinationCity: String,
        destinationLat: Double,
        destinationLng: Double
    ): List<RoutePoint> {
        val start = RoutePoint(originCity, originLat, originLng)
        val end = RoutePoint(destinationCity, destinationLat, destinationLng)

        if (originCity.equals(destinationCity, ignoreCase = true)) {
            // Intra-city delivery (e.g., Akwa -> Bonabéri in Douala)
            val midLat = (originLat + destinationLat) / 2.0 + 0.012
            val midLng = (originLng + destinationLng) / 2.0 + 0.015
            return listOf(
                start,
                RoutePoint("$originCity Relay", midLat, midLng),
                end
            )
        }

        val originHub = findHubByName(originCity)
        val destHub = findHubByName(destinationCity)

        // Shortest hub path using BFS on Cameroon highway graph
        val adjacency = mutableMapOf<String, MutableSet<String>>()
        for (corridor in nationalHighways) {
            for (i in 0 until corridor.size - 1) {
                val a = corridor[i]
                val b = corridor[i + 1]
                adjacency.getOrPut(a) { mutableSetOf() }.add(b)
                adjacency.getOrPut(b) { mutableSetOf() }.add(a)
            }
        }

        val queue = ArrayDeque<List<String>>()
        val visited = mutableSetOf(originHub.id)
        queue.add(listOf(originHub.id))
        var foundPath: List<String>? = null

        while (queue.isNotEmpty()) {
            val path = queue.removeFirst()
            val last = path.last()
            if (last == destHub.id) {
                foundPath = path
                break
            }
            for (neighbor in adjacency[last].orEmpty()) {
                if (visited.add(neighbor)) {
                    queue.add(path + neighbor)
                }
            }
        }

        if (foundPath == null || foundPath.size <= 2) {
            val midLat = (originLat + destinationLat) / 2.0
            val midLng = (originLng + destinationLng) / 2.0
            return listOf(start, RoutePoint("Highway Checkpoint", midLat, midLng), end)
        }

        val intermediate = foundPath.drop(1).dropLast(1).mapNotNull { id ->
            findHubById(id)?.let { RoutePoint(it.name, it.lat, it.lng) }
        }
        return listOf(start) + intermediate + listOf(end)
    }

    /**
     * Expands major Cameroon highway segments with intermediate road-following coordinates
     * so routes align closely with real National Highways (N1, N3, N5, N7, N8) on the live map.
     */
    fun buildDetailedRoadGeometry(
        originCity: String,
        originLat: Double,
        originLng: Double,
        destinationCity: String,
        destinationLat: Double,
        destinationLng: Double
    ): List<RoutePoint> {
        val base = buildRouteWaypoints(
            originCity, originLat, originLng,
            destinationCity, destinationLat, destinationLng
        )
        if (base.size < 2 || originCity.equals(destinationCity, ignoreCase = true)) {
            return base
        }

        val result = mutableListOf<RoutePoint>()
        for (i in 0 until base.size - 1) {
            val a = base[i]
            val b = base[i + 1]
            if (i == 0) result.add(a)
            val keyForward = "${a.label.lowercase()}->${b.label.lowercase()}"
            val keyReverse = "${b.label.lowercase()}->${a.label.lowercase()}"
            val midPoints = highwaySegmentCurves[keyForward]
                ?: highwaySegmentCurves[keyReverse]?.reversed()
            if (midPoints != null) {
                result.addAll(midPoints)
            }
            result.add(b)
        }
        return result
    }

    private val highwaySegmentCurves: Map<String, List<RoutePoint>> = mapOf(
        "douala->edéa" to listOf(
            RoutePoint("Dibamba", 3.9975, 9.8475),
            RoutePoint("Dizangué Jct", 3.8790, 9.9950)
        ),
        "edéa->yaoundé" to listOf(
            RoutePoint("Pouma", 3.8520, 10.5175),
            RoutePoint("Boumnyébel", 3.8890, 10.8580),
            RoutePoint("Matomb", 3.9035, 11.0695),
            RoutePoint("Nomayos", 3.8065, 11.3910)
        ),
        "douala->nkongsamba" to listOf(
            RoutePoint("Bonabéri", 4.0750, 9.6820),
            RoutePoint("Mbanga", 4.5016, 9.5671),
            RoutePoint("Loum", 4.7182, 9.7351)
        ),
        "nkongsamba->bafoussam" to listOf(
            RoutePoint("Melong", 5.1210, 9.9610),
            RoutePoint("Kekem", 5.1610, 10.0250),
            RoutePoint("Bafang", 5.1570, 10.1771),
            RoutePoint("Bandjoun", 5.3757, 10.4133)
        ),
        "bafoussam->bamenda" to listOf(
            RoutePoint("Mbouda", 5.6261, 10.2542),
            RoutePoint("Santa", 5.7920, 10.1530)
        ),
        "douala->buea" to listOf(
            RoutePoint("Bonabéri", 4.0750, 9.6820),
            RoutePoint("Tiko", 4.0750, 9.3600),
            RoutePoint("Mutengene", 4.0910, 9.3140)
        ),
        "buea->limbe" to listOf(
            RoutePoint("Mutengene", 4.0910, 9.3140),
            RoutePoint("Ombe", 4.0520, 9.2860)
        ),
        "edéa->kribi" to listOf(
            RoutePoint("Dehane", 3.4880, 10.0950),
            RoutePoint("Bipindi Jct", 3.1950, 10.0210)
        ),
        "yaoundé->bafoussam" to listOf(
            RoutePoint("Obala", 4.1667, 11.5333),
            RoutePoint("Bafia", 4.7500, 11.2333),
            RoutePoint("Ndikiniméki", 4.7640, 10.8310),
            RoutePoint("Tonga", 4.9667, 10.7000),
            RoutePoint("Bangangté", 5.1408, 10.5253)
        ),
        "yaoundé->ebolowa" to listOf(
            RoutePoint("Mbalmayo", 3.5167, 11.5000),
            RoutePoint("Mengong", 2.9800, 11.4100)
        ),
        "yaoundé->bertoua" to listOf(
            RoutePoint("Akonolinga", 3.7667, 12.2500),
            RoutePoint("Ayos", 3.9000, 12.5167),
            RoutePoint("Abong-Mbang", 3.9833, 13.1833)
        ),
        "bertoua->ngaoundéré" to listOf(
            RoutePoint("Garoua-Boulaï", 5.8833, 14.5500),
            RoutePoint("Meiganga", 6.5167, 14.3000)
        ),
        "ngaoundéré->garoua" to listOf(
            RoutePoint("Mbé", 7.8500, 13.5950),
            RoutePoint("Gouna", 8.5200, 13.5600)
        ),
        "garoua->maroua" to listOf(
            RoutePoint("Figuil", 9.7580, 13.9630),
            RoutePoint("Guidiguis", 10.1400, 14.2300)
        )
    )

    /**
     * Interpolates current GPS coordinates along the multi-waypoint route given progress [0.0..1.0].
     */
    fun interpolateAlongRoute(waypoints: List<RoutePoint>, progress: Double): Pair<Double, Double> {
        if (waypoints.isEmpty()) return 4.0511 to 9.7679
        if (waypoints.size == 1) return waypoints.first().lat to waypoints.first().lng
        val clamped = progress.coerceIn(0.0, 1.0)
        if (clamped <= 0.0) return waypoints.first().lat to waypoints.first().lng
        if (clamped >= 1.0) return waypoints.last().lat to waypoints.last().lng

        val segmentDistances = mutableListOf<Double>()
        var total = 0.0
        for (i in 0 until waypoints.size - 1) {
            val d = haversineKm(
                waypoints[i].lat, waypoints[i].lng,
                waypoints[i + 1].lat, waypoints[i + 1].lng
            ).coerceAtLeast(0.5)
            segmentDistances.add(d)
            total += d
        }

        val target = clamped * total
        var acc = 0.0
        for (i in segmentDistances.indices) {
            val seg = segmentDistances[i]
            if (acc + seg >= target || i == segmentDistances.lastIndex) {
                val localT = ((target - acc) / seg).coerceIn(0.0, 1.0)
                val p1 = waypoints[i]
                val p2 = waypoints[i + 1]
                val lat = p1.lat + (p2.lat - p1.lat) * localT
                val lng = p1.lng + (p2.lng - p1.lng) * localT
                return lat to lng
            }
            acc += seg
        }
        return waypoints.last().lat to waypoints.last().lng
    }

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun routeDistanceKm(waypoints: List<RoutePoint>): Int {
        if (waypoints.size < 2) return 8
        var sum = 0.0
        for (i in 0 until waypoints.size - 1) {
            sum += haversineKm(
                waypoints[i].lat, waypoints[i].lng,
                waypoints[i + 1].lat, waypoints[i + 1].lng
            )
        }
        // Road factor ~1.22x straight-line distance in Cameroon
        return (sum * 1.22).roundToInt().coerceAtLeast(5)
    }

    fun estimatedTravelText(distanceKm: Int, carrier: String): String {
        if (distanceKm <= 25) {
            return if (carrier.contains("Moto", ignoreCase = true)) "35–55 min" else "1–2 hrs"
        }
        val avgSpeedKmh = when {
            carrier.contains("Moto", ignoreCase = true) -> 40.0
            else -> 58.0
        }
        val hours = (distanceKm / avgSpeedKmh).coerceAtLeast(1.0)
        return if (hours < 24.0) {
            val h = hours.roundToInt().coerceAtLeast(1)
            "~$h ${if (h == 1) "hr" else "hrs"}"
        } else {
            val days = (hours / 12.0).roundToInt().coerceAtLeast(1)
            "~$days ${if (days == 1) "day" else "days"}"
        }
    }

    fun generateTrackingCode(originCity: String): String {
        val code = findHubByName(originCity).code
        val randomNum = (1000..9999).random()
        return "CM-$code-$randomNum"
    }

    fun isWithinCameroonBounds(lat: Double, lng: Double): Boolean {
        return lat in 1.15..13.45 && lng in 8.15..16.55
    }

    fun nearestHubWithDistanceKm(lat: Double, lng: Double): Pair<CameroonHub, Int> {
        var bestHub = hubs.first()
        var bestDist = Double.MAX_VALUE
        for (hub in hubs) {
            val d = haversineKm(lat, lng, hub.lat, hub.lng)
            if (d < bestDist) {
                bestDist = d
                bestHub = hub
            }
        }
        return bestHub to bestDist.roundToInt().coerceAtLeast(0)
    }

    fun describeCarrierGpsLocation(lat: Double, lng: Double): String {
        return if (isWithinCameroonBounds(lat, lng)) {
            val (hub, distKm) = nearestHubWithDistanceKm(lat, lng)
            if (distKm <= 8) {
                "Carrier GPS · ${hub.name}"
            } else {
                "Carrier GPS · $distKm km from ${hub.name}"
            }
        } else {
            String.format(java.util.Locale.US, "Carrier GPS · %.4f°, %.4f°", lat, lng)
        }
    }

    fun estimateRouteProgressFromGps(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        gpsLat: Double,
        gpsLng: Double,
        fallbackProgress: Double
    ): Double {
        if (!isWithinCameroonBounds(gpsLat, gpsLng)) {
            return fallbackProgress.coerceIn(0.0, 0.99)
        }
        val totalDist = haversineKm(originLat, originLng, destLat, destLng)
        if (totalDist < 0.5) return fallbackProgress.coerceIn(0.0, 0.99)
        val distToDest = haversineKm(gpsLat, gpsLng, destLat, destLng)
        return (1.0 - (distToDest / totalDist)).coerceIn(0.05, 0.98)
    }
}
