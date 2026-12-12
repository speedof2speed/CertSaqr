package com.certsaqr.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val SUPPORT_EMAIL = "info@yass.com"
/** The tawk.to Direct Chat Link, e.g. https://tawk.to/chat/PROPERTY_ID/WIDGET_ID */
const val CHAT_URL = ""

data class Employee(val name: String, val id: String, val job: String)
data class Cert(val who: String, val type: String, val date: LocalDate) {
    fun daysLeft(): Long = ChronoUnit.DAYS.between(LocalDate.now(), date)
}

/** Sample prices in QAR. Yearly is 10 months. */
enum class Plan(val limit: Int, val month: Int) { Starter(10, 49), Business(50, 149), Enterprise(500, 399) }

data class Account(
    val email: String, val salt: String, val hash: String,
    val company: String, val cr: String, val contact: String, val phone: String, val city: String,
    val staff: Int, val plan: Plan, val yearly: Boolean = false,
    val employees: List<Employee> = emptyList(), val certs: List<Cert> = emptyList()
)

fun hashPassword(password: String, salt: String): String {
    val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(), 120_000, 256)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.toHex()
}

fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()

private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

fun teamIsWorking(now: ZonedDateTime = ZonedDateTime.now(ZoneId.of("Asia/Qatar"))) =
    now.dayOfWeek !in listOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY) && now.hour in 8..16

/** All data stays on this phone. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("data", Context.MODE_PRIVATE)
    private val reminders = context.getSharedPreferences("certs", Context.MODE_PRIVATE)

    fun current(): Account? = find(prefs.getString("session", "").orEmpty())

    fun find(email: String): Account? = all().optJSONObject(email)?.let { read(it) }

    fun save(a: Account) {
        val all = all().put(a.email, write(a))
        prefs.edit().putString("accounts", all.toString()).putString("session", a.email).apply()
        syncReminders(a)
    }

    fun logout() {
        prefs.edit().remove("session").apply()
        syncReminders(null)
    }

    private fun syncReminders(a: Account?) {
        val times = a?.certs.orEmpty().map { it.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        reminders.edit().putString("list", JSONArray(times).toString()).apply()
    }

    private fun all() = JSONObject(prefs.getString("accounts", "{}") ?: "{}")

    private fun write(a: Account) = JSONObject()
        .put("email", a.email).put("salt", a.salt).put("hash", a.hash).put("company", a.company)
        .put("cr", a.cr).put("contact", a.contact).put("phone", a.phone).put("city", a.city)
        .put("staff", a.staff).put("plan", a.plan.name).put("yearly", a.yearly)
        .put("employees", JSONArray(a.employees.map { JSONObject().put("name", it.name).put("id", it.id).put("job", it.job) }))
        .put("certs", JSONArray(a.certs.map { JSONObject().put("who", it.who).put("type", it.type).put("date", it.date.toString()) }))

    private fun read(o: JSONObject) = Account(
        o.getString("email"), o.getString("salt"), o.getString("hash"), o.getString("company"),
        o.getString("cr"), o.getString("contact"), o.getString("phone"), o.getString("city"),
        o.getInt("staff"), Plan.valueOf(o.getString("plan")), o.getBoolean("yearly"),
        o.getJSONArray("employees").objects().map { Employee(it.getString("name"), it.getString("id"), it.getString("job")) },
        o.getJSONArray("certs").objects().map { Cert(it.getString("who"), it.getString("type"), LocalDate.parse(it.getString("date"))) }
    )

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
