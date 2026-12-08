package com.phptrainer.app.data

/**
 * Offline analysis of a pasted job posting: finds the skills it asks for and maps them to topics,
 * so preparation can focus on what this particular company needs.
 */
object VacancyAnalyzer {

    enum class Coverage { FULL, PARTIAL, NONE }

    data class Skill(
        val name: String,
        val patterns: List<Regex>,
        /** Topic ids that train this skill; empty when the app has no content for it. */
        val topics: List<String>,
        val coverage: Coverage = Coverage.FULL,
    )

    data class Result(
        val skills: List<Skill>,
        /** Topic id to number of matched skills, most relevant first. */
        val topicWeights: List<Pair<String, Int>>,
        val seniority: String?,
        val otherLanguages: List<String>,
        val remote: Boolean,
    ) {
        val gaps: List<Skill> get() = skills.filter { it.coverage != Coverage.FULL }
    }

    private fun r(vararg p: String) = p.map { Regex(it, RegexOption.IGNORE_CASE) }

    val SKILLS = listOf(
        Skill("PHP 8", r("""\bphp\s*8""", """\bphp\b"""), listOf("php")),
        Skill("Laravel", r("""\blaravel\b""", """\beloquent\b""", """\bhorizon\b"""), listOf("laravel")),
        Skill("Symfony", r("""\bsymfony\b""", """\bdoctrine\b"""), listOf("php", "architecture"), Coverage.PARTIAL),
        Skill("React", r("""\breact(\.js|js)?\b""", """\bnext\.?js\b"""), listOf("react")),
        Skill("TypeScript", r("""\btypescript\b""", """\bts\b"""), listOf("react")),
        Skill("Vue", r("""\bvue(\.js|js)?\b""", """\bnuxt\b"""), emptyList(), Coverage.NONE),
        Skill("MySQL / PostgreSQL", r("""\bmysql\b""", """\bpostgres(ql)?\b""", """\bmariadb\b""", """\bsql\b"""), listOf("databases")),
        Skill("Redis", r("""\bredis\b"""), listOf("databases")),
        Skill("Elasticsearch", r("""\belastic(search)?\b""", """\bopensearch\b""", """\bmeilisearch\b"""), listOf("system_design"), Coverage.PARTIAL),
        Skill("REST / API design", r("""\brest(ful)?\b""", """\bapi(s)?\b""", """\bopenapi\b"""), listOf("api_security")),
        Skill("GraphQL", r("""\bgraphql\b"""), listOf("api_security"), Coverage.PARTIAL),
        Skill("Security / OWASP", r("""\bowasp\b""", """\bsecurity\b""", """\boauth\b""", """\bjwt\b"""), listOf("api_security", "code_review")),
        Skill("Queues / messaging", r("""\bqueues?\b""", """\brabbitmq\b""", """\bkafka\b""", """\bsqs\b""", """\bevent[- ]driven\b"""), listOf("architecture", "laravel")),
        Skill("Architecture / DDD", r("""\bddd\b""", """domain[- ]driven""", """\bmicroservices?\b""", """\bhexagonal\b""", """\bsolid\b""", """\bclean architecture\b"""), listOf("architecture")),
        Skill("System design / scalability", r("""system design""", """\bscalab""", """high[- ]load""", """\bdistributed\b"""), listOf("system_design", "architecture")),
        Skill("Docker / Kubernetes", r("""\bdocker\b""", """\bkubernetes\b""", """\bk8s\b""", """\bcontainers?\b"""), listOf("devops")),
        Skill("Cloud (AWS / GCP / Azure)", r("""\baws\b""", """\bgcp\b""", """google cloud""", """\bazure\b"""), listOf("devops"), Coverage.PARTIAL),
        Skill("CI/CD", r("""ci\s*/\s*cd""", """\bgithub actions\b""", """\bgitlab\b""", """\bjenkins\b"""), listOf("devops")),
        Skill("Testing", r("""\bphpunit\b""", """\bpest\b""", """\btdd\b""", """\bunit tests?\b""", """\bjest\b""", """\bcypress\b""", """\bplaywright\b""", """\btesting\b"""), listOf("devops", "code_review")),
        Skill("Code review", r("""code reviews?"""), listOf("code_review")),
        Skill("Legacy / refactoring", r("""\blegacy\b""", """\brefactor"""), listOf("code_review", "behavioral")),
        Skill("AI coding tools", r("""\bcopilot\b""", """\bcursor\b""", """\bllms?\b""", """\bai[- ](assisted|tools)\b""", """\bclaude\b""", """\bopenai\b"""), listOf("devops"), Coverage.PARTIAL),
        Skill("Mentoring / leadership", r("""\bmentor""", """\blead(ership)?\b""", """\bcoach"""), listOf("behavioral")),
        Skill("Agile / Scrum", r("""\bagile\b""", """\bscrum\b""", """\bkanban\b"""), listOf("behavioral")),
        Skill("Stakeholder communication", r("""\bstakeholders?\b""", """product (managers?|owners?)""", """\bcross[- ]functional\b"""), listOf("behavioral")),
        Skill("English", r("""\benglish\b""", """\bb2\b""", """\bc1\b"""), listOf("english")),
    )

    fun analyze(text: String): Result {
        val skills = SKILLS.filter { s -> s.patterns.any { it.containsMatchIn(text) } }
        val weights = skills.flatMap { it.topics }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key to it.value }
        val seniority = Regex("""\b(senior|lead|principal|staff|middle|mid[- ]level|junior)\b""", RegexOption.IGNORE_CASE)
            .find(text)?.value?.lowercase()
        val languages = listOf("German" to "german|deutsch", "Dutch" to "dutch|nederlands", "French" to "french|français",
            "Polish" to "polish", "Spanish" to "spanish|español")
            .filter { (_, p) -> Regex("""\b($p)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) }
            .map { it.first }
        val remote = Regex("""\b(remote|hybrid|home[- ]office|work from home)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return Result(skills, weights, seniority, languages, remote)
    }
}
