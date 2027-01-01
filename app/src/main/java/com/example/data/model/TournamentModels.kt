package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class TournamentTeam(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val code: String,
    val colorHex: String = "",
    val players: List<String> = emptyList()
)

data class TournamentFixture(
    val id: String = UUID.randomUUID().toString().take(8),
    val roundLabel: String = "League",
    val matchNumber: Int = 1,
    val teamAId: String,
    val teamBId: String,
    val matchId: String = ""
)

data class CricketTournament(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val format: String = MatchFormat.T20I.name,
    val totalOvers: Long = 20L,
    val maxOversPerBowler: Long = 4L,
    val venue: String = "Stadium",
    val drsPerTeam: Int = 2,
    val doubleRoundRobin: Boolean = false,
    val teams: List<TournamentTeam> = emptyList(),
    val fixtures: List<TournamentFixture> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val formatEnum: MatchFormat get() = MatchFormat.safeValueOf(format)

    fun teamById(id: String): TournamentTeam? = teams.firstOrNull { it.id == id }
}

object TournamentCodec {
    fun encodePayload(tournament: CricketTournament): String {
        val root = JSONObject()
        root.put("drsPerTeam", tournament.drsPerTeam.coerceIn(0, 10))
        root.put("doubleRoundRobin", tournament.doubleRoundRobin)

        val teamsArr = JSONArray()
        tournament.teams.forEach { t ->
            teamsArr.put(JSONObject().apply {
                put("id", t.id.take(32))
                put("name", t.name.trim().take(60))
                put("code", t.code.trim().uppercase().take(6))
                put("colorHex", t.colorHex.trim().take(10))
                put("players", JSONArray(t.players.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct()))
            })
        }
        root.put("teams", teamsArr)

        val fixArr = JSONArray()
        tournament.fixtures.forEach { f ->
            fixArr.put(JSONObject().apply {
                put("id", f.id.take(32))
                put("roundLabel", f.roundLabel.trim().take(32))
                put("matchNumber", f.matchNumber)
                put("teamAId", f.teamAId.take(32))
                put("teamBId", f.teamBId.take(32))
                put("matchId", f.matchId.trim().take(100))
            })
        }
        root.put("fixtures", fixArr)
        return root.toString()
    }

    fun decode(
        id: String,
        userId: String,
        name: String,
        format: String,
        totalOvers: Long,
        maxOversPerBowler: Long,
        venue: String,
        tournamentJson: String,
        updatedAtMillis: Long = 0L
    ): CricketTournament {
        val obj = runCatching { JSONObject(tournamentJson) }.getOrNull() ?: JSONObject()
        val teams = mutableListOf<TournamentTeam>()
        val tArr = obj.optJSONArray("teams")
        if (tArr != null) {
            for (i in 0 until tArr.length()) {
                val o = tArr.optJSONObject(i) ?: continue
                val pArr = o.optJSONArray("players")
                val players = mutableListOf<String>()
                if (pArr != null) {
                    for (j in 0 until pArr.length()) {
                        val p = pArr.optString(j).trim()
                        if (p.isNotBlank()) players.add(p)
                    }
                }
                val tName = o.optString("name").trim()
                if (tName.isBlank()) continue
                teams.add(
                    TournamentTeam(
                        id = o.optString("id").ifBlank { "t_${i + 1}" },
                        name = tName,
                        code = o.optString("code").ifBlank { tName.take(3).uppercase() },
                        colorHex = o.optString("colorHex"),
                        players = players
                    )
                )
            }
        }
        val fixtures = mutableListOf<TournamentFixture>()
        val fArr = obj.optJSONArray("fixtures")
        if (fArr != null) {
            for (i in 0 until fArr.length()) {
                val o = fArr.optJSONObject(i) ?: continue
                val aId = o.optString("teamAId")
                val bId = o.optString("teamBId")
                if (aId.isBlank() || bId.isBlank()) continue
                fixtures.add(
                    TournamentFixture(
                        id = o.optString("id").ifBlank { "f_${i + 1}" },
                        roundLabel = o.optString("roundLabel").ifBlank { "League" },
                        matchNumber = o.optInt("matchNumber", i + 1),
                        teamAId = aId,
                        teamBId = bId,
                        matchId = o.optString("matchId")
                    )
                )
            }
        }
        return CricketTournament(
            id = id,
            userId = userId,
            name = name,
            format = format,
            totalOvers = totalOvers,
            maxOversPerBowler = maxOversPerBowler,
            venue = venue,
            drsPerTeam = obj.optInt("drsPerTeam", 2).coerceIn(0, 10),
            doubleRoundRobin = obj.optBoolean("doubleRoundRobin", false),
            teams = teams,
            fixtures = fixtures,
            updatedAtMillis = updatedAtMillis
        )
    }

    fun generateRoundRobinFixtures(
        teams: List<TournamentTeam>,
        doubleRoundRobin: Boolean
    ): List<TournamentFixture> {
        if (teams.size < 2) return emptyList()
        val list = mutableListOf<TournamentFixture>()
        var num = 1
        val legs = if (doubleRoundRobin) 2 else 1
        for (leg in 0 until legs) {
            for (i in 0 until teams.size) {
                for (j in i + 1 until teams.size) {
                    val a = if (leg == 0) teams[i] else teams[j]
                    val b = if (leg == 0) teams[j] else teams[i]
                    list.add(
                        TournamentFixture(
                            id = "fx_${num}_${a.id.take(4)}_${b.id.take(4)}",
                            roundLabel = if (doubleRoundRobin) "Leg ${leg + 1}" else "League",
                            matchNumber = num,
                            teamAId = a.id,
                            teamBId = b.id
                        )
                    )
                    num++
                }
            }
        }
        return list
    }

    fun mergeRoundRobinFixtures(
        existingFixtures: List<TournamentFixture>,
        teams: List<TournamentTeam>,
        doubleRoundRobin: Boolean
    ): List<TournamentFixture> {
        if (teams.size < 2) return existingFixtures
        val started = existingFixtures.filter { it.matchId.isNotBlank() }
        val existingKeys = started.map { "${it.teamAId}|${it.teamBId}" }.toMutableSet()
        val existingUnplayedKeys = existingFixtures
            .filter { it.matchId.isBlank() }
            .map { "${it.teamAId}|${it.teamBId}" }
            .toSet()
        val generated = generateRoundRobinFixtures(teams, doubleRoundRobin)
        val merged = existingFixtures.toMutableList()
        var nextNum = (merged.maxOfOrNull { it.matchNumber } ?: 0) + 1
        generated.forEach { g ->
            val key = "${g.teamAId}|${g.teamBId}"
            val revKey = "${g.teamBId}|${g.teamAId}"
            val alreadyExists = if (doubleRoundRobin) {
                key in existingKeys || key in existingUnplayedKeys
            } else {
                key in existingKeys || revKey in existingKeys || key in existingUnplayedKeys || revKey in existingUnplayedKeys
            }
            if (!alreadyExists) {
                merged.add(
                    g.copy(
                        id = "fx_${nextNum}_${g.teamAId.take(4)}_${g.teamBId.take(4)}",
                        matchNumber = nextNum
                    )
                )
                existingKeys.add(key)
                nextNum++
            }
        }
        return merged
    }

    fun computeStandings(
        tournament: CricketTournament,
        allMatches: List<CricketMatch>
    ): com.example.domain.DlsAndSeries.SeriesStandings {
        val byId = allMatches.associateBy { it.id }
        val linkedIds = tournament.fixtures.mapNotNull { it.matchId.takeIf(String::isNotBlank) }.toSet()
        val key = tournament.name.trim().lowercase()

        val tMatches = allMatches.filter { m ->
            m.id in linkedIds || (key.isNotBlank() && m.snapshot.seriesName.trim().lowercase() == key)
        }

        data class Acc(
            val team: TournamentTeam,
            var played: Int = 0,
            var won: Int = 0,
            var lost: Int = 0,
            var tied: Int = 0,
            var noResult: Int = 0,
            var points: Int = 0,
            var runsScored: Int = 0,
            var oversFaced: Double = 0.0,
            var runsConceded: Int = 0,
            var oversBowled: Double = 0.0
        )

        val map = linkedMapOf<String, Acc>()
        tournament.teams.forEach { t ->
            map[t.name.trim().lowercase()] = Acc(t)
        }
        fun getAcc(name: String, code: String): Acc {
            val k = name.trim().lowercase()
            return map.getOrPut(k) {
                Acc(TournamentTeam(id = k.take(8), name = name.trim(), code = code.trim().ifBlank { name.take(3).uppercase() }))
            }
        }

        var completedCount = 0
        val processedIds = mutableSetOf<String>()
        tMatches.forEach { m ->
            if (!processedIds.add(m.id)) return@forEach
            val snap = m.snapshot
            val i1 = snap.innings1
            val i2 = snap.innings2 ?: return@forEach
            if (m.statusEnum != MatchStatus.COMPLETED) return@forEach
            completedCount++

            val acc1 = getAcc(i1.battingTeam, i1.battingCode)
            val acc2 = getAcc(i1.bowlingTeam, i1.bowlingCode)
            val resLower = m.resultText.lowercase()
            val isNoResult = resLower.contains("no result") || resLower.contains("abandoned")
            val isTie = resLower.contains("tied")
            val maxW = snap.maxWickets
            val allocatedOvers = m.effectiveTotalOvers.toDouble().coerceAtLeast(0.0)
            val i1Overs = if (allocatedOvers > 0 && i1.wickets >= maxW) allocatedOvers else i1.legalBalls / 6.0
            val i2Overs = if (allocatedOvers > 0 && i2.wickets >= maxW) allocatedOvers else i2.legalBalls / 6.0

            acc1.played++
            acc2.played++
            if (isNoResult) {
                acc1.noResult++; acc2.noResult++
                acc1.points += 1; acc2.points += 1
                return@forEach
            }
            acc1.runsScored += i1.runs
            acc1.oversFaced += i1Overs
            acc1.runsConceded += i2.runs
            acc1.oversBowled += i2Overs

            acc2.runsScored += i2.runs
            acc2.oversFaced += i2Overs
            acc2.runsConceded += i1.runs
            acc2.oversBowled += i1Overs

            val target = m.target.toInt().takeIf { it > 0 } ?: (i1.runs + 1)
            when {
                isTie -> {
                    acc1.tied++; acc2.tied++
                    acc1.points += 1; acc2.points += 1
                }
                i2.runs >= target -> {
                    acc2.won++; acc1.lost++
                    acc2.points += 2
                }
                else -> {
                    acc1.won++; acc2.lost++
                    acc1.points += 2
                }
            }
        }

        val rows = map.values.map { a ->
            val forRate = if (a.oversFaced > 0.0) a.runsScored / a.oversFaced else 0.0
            val againstRate = if (a.oversBowled > 0.0) a.runsConceded / a.oversBowled else 0.0
            com.example.domain.DlsAndSeries.SeriesStandingRow(
                teamName = a.team.name,
                teamCode = a.team.code,
                played = a.played,
                won = a.won,
                lost = a.lost,
                tied = a.tied,
                noResult = a.noResult,
                points = a.points,
                runsScored = a.runsScored,
                oversFaced = a.oversFaced,
                runsConceded = a.runsConceded,
                oversBowled = a.oversBowled,
                netRunRate = forRate - againstRate
            )
        }.sortedWith(
            compareByDescending<com.example.domain.DlsAndSeries.SeriesStandingRow> { it.points }
                .thenByDescending { it.won }
                .thenByDescending { it.netRunRate }
                .thenBy { it.teamName }
        )

        val totalFixtures = maxOf(tournament.fixtures.size, tMatches.size)
        return com.example.domain.DlsAndSeries.SeriesStandings(
            seriesName = tournament.name,
            totalMatches = totalFixtures,
            completedMatches = maxOf(completedCount, byId.values.count { it.id in linkedIds && it.statusEnum == MatchStatus.COMPLETED }),
            rows = rows
        )
    }

    fun encodeTournamentList(list: List<CricketTournament>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("userId", t.userId)
                put("name", t.name)
                put("format", t.format)
                put("totalOvers", t.totalOvers)
                put("maxOversPerBowler", t.maxOversPerBowler)
                put("venue", t.venue)
                put("updatedAtMillis", t.updatedAtMillis)
                put("tournamentJson", encodePayload(t))
            })
        }
        return arr.toString()
    }

    fun decodeTournamentList(raw: String): List<CricketTournament> {
        if (raw.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<CricketTournament>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isBlank()) continue
            out.add(
                decode(
                    id = o.optString("id").ifBlank { "tn_${i + 1}" },
                    userId = o.optString("userId"),
                    name = name,
                    format = o.optString("format", MatchFormat.T20I.name),
                    totalOvers = o.optLong("totalOvers", 20L),
                    maxOversPerBowler = o.optLong("maxOversPerBowler", 4L),
                    venue = o.optString("venue", "Stadium"),
                    tournamentJson = o.optString("tournamentJson", "{}"),
                    updatedAtMillis = o.optLong("updatedAtMillis", 0L)
                )
            )
        }
        return out
    }
}
