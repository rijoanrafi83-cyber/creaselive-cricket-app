package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TournamentType(val label: String, val subtitle: String) {
    LEAGUE("Points Table", "Round-robin league with NRR"),
    KNOCKOUT("Knockout", "Elimination bracket to Final");

    companion object {
        fun safeValueOf(raw: String?): TournamentType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LEAGUE
    }
}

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
    val matchId: String = "",
    val round: Int = 1,
    val nextFixtureId: String = "",
    val nextSlot: String = "" // "A" or "B"
)

data class ResolvedBracketFixture(
    val fixture: TournamentFixture,
    val teamA: TournamentTeam?,
    val teamB: TournamentTeam?,
    val winnerTeam: TournamentTeam?,
    val linkedMatch: CricketMatch?
)

data class ResolvedBracket(
    val rounds: List<Pair<String, List<ResolvedBracketFixture>>>,
    val fixturesById: Map<String, ResolvedBracketFixture>,
    val championTeam: TournamentTeam?,
    val completedMatches: Int,
    val totalMatches: Int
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
    val tournamentType: String = TournamentType.LEAGUE.name,
    val teams: List<TournamentTeam> = emptyList(),
    val fixtures: List<TournamentFixture> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val formatEnum: MatchFormat get() = MatchFormat.safeValueOf(format)
    val typeEnum: TournamentType get() = TournamentType.safeValueOf(tournamentType)
    val isKnockout: Boolean get() = typeEnum == TournamentType.KNOCKOUT

    fun teamById(id: String): TournamentTeam? = teams.firstOrNull { it.id == id }
}

object TournamentCodec {
    fun encodePayload(tournament: CricketTournament): String {
        val root = JSONObject()
        root.put("drsPerTeam", tournament.drsPerTeam.coerceIn(0, 10))
        root.put("doubleRoundRobin", tournament.doubleRoundRobin)
        root.put("tournamentType", tournament.typeEnum.name)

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
                put("round", f.round.coerceAtLeast(1))
                put("nextFixtureId", f.nextFixtureId.take(32))
                put("nextSlot", f.nextSlot.trim().uppercase().take(1))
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
        val tournamentType = TournamentType.safeValueOf(obj.optString("tournamentType")).name
        val isKo = tournamentType == TournamentType.KNOCKOUT.name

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
                val nextFix = o.optString("nextFixtureId")
                if (!isKo && nextFix.isBlank() && (aId.isBlank() || bId.isBlank())) continue
                fixtures.add(
                    TournamentFixture(
                        id = o.optString("id").ifBlank { "f_${i + 1}" },
                        roundLabel = o.optString("roundLabel").ifBlank { if (isKo) "Knockout" else "League" },
                        matchNumber = o.optInt("matchNumber", i + 1),
                        teamAId = aId,
                        teamBId = bId,
                        matchId = o.optString("matchId"),
                        round = o.optInt("round", 1).coerceAtLeast(1),
                        nextFixtureId = nextFix,
                        nextSlot = o.optString("nextSlot").trim().uppercase().take(1)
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
            tournamentType = tournamentType,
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
                            teamBId = b.id,
                            round = leg + 1
                        )
                    )
                    num++
                }
            }
        }
        return list
    }

    /**
     * Generates a clean single-elimination Knockout bracket for 2..16 teams.
     * When team count is not a power of 2, top seeds receive automatic Round-1 BYEs
     * directly into Round 2, and every match links to its next bracket slot via
     * nextFixtureId / nextSlot ("A" or "B").
     */
    fun generateKnockoutBracketFixtures(
        teams: List<TournamentTeam>,
        shuffle: Boolean = false
    ): List<TournamentFixture> {
        if (teams.size < 2) return emptyList()
        val ordered = if (shuffle) teams.shuffled() else teams
        val n = ordered.size.coerceAtMost(16)
        val seeded = ordered.take(n)

        var bracketSize = 2
        while (bracketSize < n) bracketSize *= 2

        val totalRounds = Integer.numberOfTrailingZeros(bracketSize)

        fun roundDisplayLabel(roundIdx: Int, matchIndexInRound: Int, matchesInRound: Int): String {
            val remaining = bracketSize / (1 shl (roundIdx - 1))
            val base = when (remaining) {
                2 -> "Final"
                4 -> "Semi-Final"
                8 -> "Quarter-Final"
                16 -> "Round of 16"
                else -> "Round $roundIdx"
            }
            return if (matchesInRound == 1) base else "$base ${matchIndexInRound + 1}"
        }

        // Standard bracket seed order so top seeds meet as late as possible and get BYEs naturally
        fun seedOrder(size: Int): List<Int> {
            var cur = listOf(1, 2)
            while (cur.size < size) {
                val sum = cur.size * 2 + 1
                cur = cur.flatMap { listOf(it, sum - it) }
            }
            return cur
        }

        val slots = seedOrder(bracketSize).map { seed ->
            if (seed <= n) seeded[seed - 1].id else ""
        }

        // Build placeholder bracket tree from Final down to Round 1
        data class Node(
            val id: String,
            val round: Int,
            val indexInRound: Int,
            val label: String,
            var teamAId: String = "",
            var teamBId: String = "",
            var nextFixtureId: String = "",
            var nextSlot: String = ""
        )

        val nodesByRound = Array(totalRounds + 1) { mutableListOf<Node>() }
        for (r in totalRounds downTo 1) {
            val matchesInRound = bracketSize / (1 shl r)
            for (i in 0 until matchesInRound) {
                val id = "ko_r${r}_${i + 1}"
                val nextNode = if (r < totalRounds) nodesByRound[r + 1][i / 2] else null
                val nextSlot = if (r < totalRounds) (if (i % 2 == 0) "A" else "B") else ""
                nodesByRound[r].add(
                    Node(
                        id = id,
                        round = r,
                        indexInRound = i,
                        label = roundDisplayLabel(r, i, matchesInRound),
                        nextFixtureId = nextNode?.id.orEmpty(),
                        nextSlot = nextSlot
                    )
                )
            }
        }

        // Populate Round 1 & auto-advance BYEs into Round 2
        val round1Nodes = nodesByRound[1]
        for (i in round1Nodes.indices) {
            val a = slots[i * 2]
            val b = slots[i * 2 + 1]
            val node = round1Nodes[i]
            if (a.isNotBlank() && b.isNotBlank()) {
                node.teamAId = a
                node.teamBId = b
            } else {
                val byeTeam = a.ifBlank { b }
                if (byeTeam.isNotBlank() && node.nextFixtureId.isNotBlank()) {
                    val parent = nodesByRound[2][i / 2]
                    if (node.nextSlot == "A") parent.teamAId = byeTeam else parent.teamBId = byeTeam
                }
            }
        }

        // Drop empty BYE matches and renumber sequentially starting from Round 1 to Final
        val kept = mutableListOf<Node>()
        for (r in 1..totalRounds) {
            for (node in nodesByRound[r]) {
                val isRound1Bye = r == 1 && (node.teamAId.isBlank() || node.teamBId.isBlank())
                if (!isRound1Bye) kept.add(node)
            }
        }

        // Clean labels for trimmed Round 1 (e.g. 5 teams -> QF 1 only instead of QF 2/3)
        val byRoundCount = kept.groupBy { it.round }
        var matchNumber = 1
        return kept.map { node ->
            val group = byRoundCount[node.round].orEmpty()
            val pos = group.indexOf(node)
            val remaining = bracketSize / (1 shl (node.round - 1))
            val base = when (remaining) {
                2 -> "Final"
                4 -> "Semi-Final"
                8 -> "Quarter-Final"
                16 -> "Round of 16"
                else -> "Round ${node.round}"
            }
            val cleanLabel = if (group.size == 1) base else "$base ${pos + 1}"
            TournamentFixture(
                id = node.id,
                roundLabel = cleanLabel,
                matchNumber = matchNumber++,
                teamAId = node.teamAId,
                teamBId = node.teamBId,
                matchId = "",
                round = node.round,
                nextFixtureId = node.nextFixtureId,
                nextSlot = node.nextSlot
            )
        }
    }

    fun generateInitialFixtures(
        tournamentType: TournamentType,
        teams: List<TournamentTeam>,
        doubleRoundRobin: Boolean,
        shuffleKnockout: Boolean = false
    ): List<TournamentFixture> = when (tournamentType) {
        TournamentType.KNOCKOUT -> generateKnockoutBracketFixtures(teams, shuffle = shuffleKnockout)
        TournamentType.LEAGUE -> generateRoundRobinFixtures(teams, doubleRoundRobin)
    }

    fun determineMatchWinner(
        match: CricketMatch,
        teamA: TournamentTeam?,
        teamB: TournamentTeam?
    ): TournamentTeam? {
        if (match.statusEnum != MatchStatus.COMPLETED) return null
        val snap = match.snapshot
        val i1 = snap.innings1
        val i2 = snap.innings2 ?: return null
        val resLower = match.resultText.lowercase()
        if (resLower.contains("no result") || resLower.contains("abandoned")) return null

        val target = match.target.toInt().takeIf { it > 0 } ?: (i1.runs + 1)
        val wonByName = when {
            resLower.contains("tied") -> {
                // Super over or explicit winner mentioned in resultText
                listOfNotNull(teamA, teamB).firstOrNull { tm ->
                    val nm = tm.name.lowercase()
                    val cd = tm.code.lowercase()
                    resLower.contains("$nm won") || resLower.contains("$cd won")
                }?.name
            }
            i2.runs >= target -> i2.battingTeam
            else -> i1.battingTeam
        } ?: return null

        val wLow = wonByName.trim().lowercase()
        return listOfNotNull(teamA, teamB).firstOrNull {
            it.name.trim().lowercase() == wLow || it.code.trim().lowercase() == wLow
        }
    }

    fun resolveKnockoutBracket(
        tournament: CricketTournament,
        allMatches: List<CricketMatch>
    ): ResolvedBracket {
        val matchesById = allMatches.associateBy { it.id }
        val teamsById = tournament.teams.associateBy { it.id }
        val sortedFixtures = tournament.fixtures.sortedWith(compareBy({ it.round }, { it.matchNumber }))

        val effectiveTeamA = sortedFixtures.associate { it.id to it.teamAId }.toMutableMap()
        val effectiveTeamB = sortedFixtures.associate { it.id to it.teamBId }.toMutableMap()
        val resolvedMap = linkedMapOf<String, ResolvedBracketFixture>()
        var completed = 0

        for (fx in sortedFixtures) {
            val aId = effectiveTeamA[fx.id].orEmpty()
            val bId = effectiveTeamB[fx.id].orEmpty()
            val tA = teamsById[aId]
            val tB = teamsById[bId]
            val linked = fx.matchId.takeIf(String::isNotBlank)?.let { matchesById[it] }
            val winner = linked?.let { determineMatchWinner(it, tA, tB) }
            if (linked?.statusEnum == MatchStatus.COMPLETED) completed++

            val updatedFx = fx.copy(teamAId = aId, teamBId = bId)
            resolvedMap[fx.id] = ResolvedBracketFixture(
                fixture = updatedFx,
                teamA = tA,
                teamB = tB,
                winnerTeam = winner,
                linkedMatch = linked
            )

            if (winner != null && fx.nextFixtureId.isNotBlank()) {
                when (fx.nextSlot.uppercase()) {
                    "A" -> effectiveTeamA[fx.nextFixtureId] = winner.id
                    "B" -> effectiveTeamB[fx.nextFixtureId] = winner.id
                }
            }
        }

        val maxRound = sortedFixtures.maxOfOrNull { it.round } ?: 1
        val finalFixture = sortedFixtures.lastOrNull { it.round == maxRound }
        val champion = finalFixture?.let { resolvedMap[it.id]?.winnerTeam }

        val grouped = sortedFixtures
            .groupBy { fx ->
                val lbl = fx.roundLabel
                when {
                    lbl.startsWith("Round of 16", ignoreCase = true) -> "Round of 16"
                    lbl.startsWith("Quarter-Final", ignoreCase = true) -> "Quarter-Finals"
                    lbl.startsWith("Semi-Final", ignoreCase = true) -> "Semi-Finals"
                    lbl.equals("Final", ignoreCase = true) -> "Final"
                    else -> if (lbl.isBlank()) "Round ${fx.round}" else lbl.replace(Regex("\\s+\\d+$"), "")
                }
            }
            .entries
            .map { (title, list) ->
                title to list.mapNotNull { resolvedMap[it.id] }
            }

        return ResolvedBracket(
            rounds = grouped,
            fixturesById = resolvedMap,
            championTeam = champion,
            completedMatches = completed,
            totalMatches = sortedFixtures.size
        )
    }

    /**
     * Propagates any completed knockout match winner into the next bracket fixture
     * so persisted fixtures stay in sync across devices.
     */
    fun syncKnockoutWinners(
        tournament: CricketTournament,
        allMatches: List<CricketMatch>
    ): CricketTournament {
        if (!tournament.isKnockout) return tournament
        val resolved = resolveKnockoutBracket(tournament, allMatches)
        var changed = false
        val updated = tournament.fixtures.map { fx ->
            val rf = resolved.fixturesById[fx.id]?.fixture ?: fx
            if (rf.teamAId != fx.teamAId || rf.teamBId != fx.teamBId) {
                changed = true
                fx.copy(teamAId = rf.teamAId, teamBId = rf.teamBId)
            } else {
                fx
            }
        }
        return if (changed) tournament.copy(fixtures = updated, updatedAtMillis = System.currentTimeMillis()) else tournament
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
        val key = tournament.name.trim().toLowerCaseSafe()

        val tMatches = allMatches.filter { m ->
            m.id in linkedIds || (key.isNotBlank() && m.snapshot.seriesName.trim().toLowerCaseSafe() == key)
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
            map[t.name.trim().toLowerCaseSafe()] = Acc(t)
        }
        fun getAcc(name: String, code: String): Acc {
            val k = name.trim().toLowerCaseSafe()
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

private fun String.toLowerCaseSafe(): String = this.lowercase()
