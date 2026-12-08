package com.phptrainer.app

import com.phptrainer.app.data.VacancyAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VacancyAnalyzerTest {
    private val posting = """
        Senior PHP Developer (Laravel + React) — Berlin, hybrid
        You will build our B2B platform with PHP 8.3, Laravel, React and TypeScript, MySQL and Redis.
        Experience with Docker, AWS and CI/CD (GitHub Actions). You write tests with PHPUnit or Pest,
        do code reviews and mentor junior developers. Nice to have: Vue, Kafka. English C1, German is a plus.
    """.trimIndent()

    @Test
    fun findsSkillsSeniorityAndLanguages() {
        val r = VacancyAnalyzer.analyze(posting)
        val names = r.skills.map { it.name }
        listOf("PHP 8", "Laravel", "React", "TypeScript", "MySQL / PostgreSQL", "Redis", "Docker / Kubernetes",
            "Cloud (AWS / GCP / Azure)", "CI/CD", "Testing", "Code review", "Mentoring / leadership", "Vue",
            "Queues / messaging", "English").forEach { assertTrue("missing $it in $names", it in names) }
        assertFalse("GraphQL" in names)
        assertEquals("senior", r.seniority)
        assertEquals(listOf("German"), r.otherLanguages)
        assertTrue(r.remote)
        assertTrue(r.gaps.any { it.name == "Vue" })
    }

    @Test
    fun everySkillPointsToExistingTopics() {
        val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
        val ids = dir.listFiles { f -> f.name.first().isDigit() }!!.map {
            Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(it.readText())!!.groupValues[1]
        }.toSet()
        VacancyAnalyzer.SKILLS.flatMap { it.topics }.forEach { assertTrue("unknown topic $it", it in ids) }
    }
}
