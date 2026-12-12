package com.certsaqr.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
private fun Panel(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, type: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(text) }
}

@Composable
fun MainActivity.LoginScreen(store: Store, done: (Account) -> Unit, go: (Screen) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxWidth(), Alignment.Center) { Icon3d(Art.Cert, 96.dp) }
    Panel("Company login") {
        Field("Email", email, { email = it }, KeyboardType.Email)
        Field("Password", password, { password = it }, KeyboardType.Password)
        Primary(if (busy) "Please wait" else "Log in", !busy) {
            busy = true
            scope.launch {
                val a = store.find(email.trim().lowercase())
                val ok = a != null && withContext(Dispatchers.Default) { hashPassword(password, a.salt) } == a.hash
                busy = false
                if (ok) done(a!!) else toast("Wrong email or password")
            }
        }
        TextButton({ go(Screen.Signup) }, Modifier.fillMaxWidth()) { Text("New company? Sign up") }
    }
}

@Composable
fun MainActivity.SignupScreen(store: Store, done: (Account) -> Unit, go: (Screen) -> Unit) {
    var company by rememberSaveable { mutableStateOf("") }
    var cr by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var staff by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Panel("Register your company") {
        Field("Company name", company, { company = it })
        Field("Commercial registration number", cr, { cr = it })
        Field("Contact person", contact, { contact = it })
        Field("Phone", phone, { phone = it }, KeyboardType.Phone)
        Field("City and country", city, { city = it })
        Field("Total number of employees", staff, { staff = it }, KeyboardType.Number)
        Field("Email", email, { email = it }, KeyboardType.Email)
        Field("Password (8 or more characters)", password, { password = it }, KeyboardType.Password)
        Field("Confirm password", confirm, { confirm = it }, KeyboardType.Password)
        Primary(if (busy) "Please wait" else "Create account", !busy) {
            val mail = email.trim().lowercase()
            val count = staff.trim().toIntOrNull()
            when {
                listOf(company, cr, contact, phone, city).any { it.isBlank() } -> toast("Fill in all company details")
                count == null || count < 1 -> toast("Enter the number of employees")
                !android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches() -> toast("Enter a valid email")
                store.find(mail) != null -> toast("This email is already registered")
                password.length < 8 || password != confirm -> toast("Passwords must match and have 8 or more characters")
                else -> {
                    busy = true
                    scope.launch {
                        val salt = newSalt()
                        val hash = withContext(Dispatchers.Default) { hashPassword(password, salt) }
                        val plan = Plan.entries.firstOrNull { count <= it.limit } ?: Plan.Enterprise
                        done(Account(mail, salt, hash, company.trim(), cr.trim(), contact.trim(), phone.trim(), city.trim(), count, plan))
                    }
                }
            }
        }
        TextButton({ go(Screen.Login) }, Modifier.fillMaxWidth()) { Text("I already have an account") }
    }
}

@Composable
private fun Tile(art: Art, value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon3d(art)
            if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun HomeScreen(me: Account, go: (Screen) -> Unit) {
    val days = me.certs.map { it.daysLeft() }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(Art.People, "${me.employees.size}", "Employees added", Modifier.weight(1f)) { go(Screen.Staff) }
        Tile(Art.Cert, "${days.count { it > 30 }}", "Valid certificates", Modifier.weight(1f)) { go(Screen.Certs) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(Art.Alert, "${days.count { it <= 30 }}", "Expired or due soon", Modifier.weight(1f)) { go(Screen.Certs) }
        Tile(Art.Plans, me.plan.name, "Current plan", Modifier.weight(1f)) { go(Screen.Plans) }
    }
    Panel("Employee usage") {
        Text("${me.employees.size} of ${me.plan.limit} in your plan. Company total: ${me.staff}.")
        LinearProgressIndicator(progress = { me.employees.size.toFloat() / me.plan.limit }, modifier = Modifier.fillMaxWidth())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(Art.Chat, "", "Support", Modifier.weight(1f)) { go(Screen.Support) }
        Tile(Art.Company, "", "Company profile", Modifier.weight(1f)) { go(Screen.Profile) }
    }
}

@Composable
private fun ConfirmDelete(what: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Delete?") }, text = { Text(what) },
        confirmButton = { TextButton({ onDelete(); onDismiss() }) { Text("Delete") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun MainActivity.StaffScreen(me: Account, update: (Account) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var id by rememberSaveable { mutableStateOf("") }
    var job by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Employee?>(null) }

    Panel("Add employee") {
        Field("Full name", name, { name = it })
        Field("Employee ID", id, { id = it })
        Field("Job title", job, { job = it })
        Primary("Add employee") {
            when {
                name.isBlank() -> toast("Enter the employee name")
                me.employees.size >= me.plan.limit -> toast("Plan limit reached. Change your plan to add more.")
                else -> {
                    update(me.copy(employees = me.employees + Employee(name.trim(), id.trim(), job.trim())))
                    name = ""; id = ""; job = ""
                }
            }
        }
    }
    Panel("Employees (${me.employees.size})") {
        me.employees.forEach { e ->
            ListItem(
                headlineContent = { Text(e.name) },
                supportingContent = { Text(listOf(e.id, e.job).filter { it.isNotEmpty() }.joinToString(" - ")) },
                trailingContent = { TextButton({ removing = e }) { Text("Delete") } }
            )
        }
    }
    removing?.let { e -> ConfirmDelete(e.name, { removing = null }) { update(me.copy(employees = me.employees - e)) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainActivity.CertsScreen(me: Account, update: (Account) -> Unit) {
    var who by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Cert?>(null) }
    var removing by remember { mutableStateOf<Cert?>(null) }
    var picking by remember { mutableStateOf(false) }
    val sorted = me.certs.sortedBy { it.date }
    val saveReport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) toast(if (writeReport(this, uri, me.company, sorted)) "Report saved" else "Could not save the report")
    }
    fun clear() { editing = null; who = ""; type = ""; date = "" }

    Panel(if (editing == null) "Add certificate" else "Edit certificate") {
        Field("Employee or equipment", who, { who = it })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            me.employees.forEach { AssistChip(onClick = { who = it.name }, label = { Text(it.name) }) }
        }
        Field("Certificate type", type, { type = it })
        OutlinedButton({ picking = true }, Modifier.fillMaxWidth()) {
            Text(if (date.isEmpty()) "Choose expiry date" else "Expires " + LocalDate.parse(date).format(dateFormat))
        }
        Primary("Save") {
            if (who.isBlank() || type.isBlank() || date.isEmpty()) toast("Enter name, type and expiry date")
            else {
                val cert = Cert(who.trim(), type.trim(), LocalDate.parse(date))
                val old = editing
                update(me.copy(certs = if (old == null) me.certs + cert else me.certs - old + cert))
                clear()
            }
        }
    }
    Panel("Expiry list") {
        if (sorted.isEmpty()) Text("Nothing added yet.")
        sorted.forEach { c ->
            val n = c.daysLeft()
            val (label, color) = when {
                n < 0 -> "Expired ${-n} day(s) ago" to MaterialTheme.colorScheme.error
                n <= 30 -> "Expires in $n day(s)" to Color(0xFFD97706)
                else -> "Valid" to Color(0xFF16A34A)
            }
            Column {
                Text("${c.who} - ${c.type}", fontWeight = FontWeight.Bold)
                Text(c.date.format(dateFormat))
                Text(label, color = color)
                Row {
                    TextButton({ editing = c; who = c.who; type = c.type; date = c.date.toString() }) { Text("Edit") }
                    TextButton({ removing = c }) { Text("Delete") }
                }
                HorizontalDivider()
            }
        }
        Primary("Save PDF report", sorted.isNotEmpty()) { saveReport.launch("certificates.pdf") }
    }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L).toString() }
                    picking = false
                }) { Text("OK") }
            }
        ) { DatePicker(state) }
    }
    removing?.let { c -> ConfirmDelete("${c.type} for ${c.who}", { removing = null }) { update(me.copy(certs = me.certs - c)); clear() } }
}

@Composable
fun MainActivity.PlansScreen(me: Account, update: (Account) -> Unit) {
    Panel("Maintenance and subscription") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!me.yearly, { update(me.copy(yearly = false)) }, { Text("Monthly") })
            FilterChip(me.yearly, { update(me.copy(yearly = true)) }, { Text("Yearly (2 months free)") })
        }
        Text("Sample prices. No payment is taken in this version.")
    }
    Plan.entries.forEach { p ->
        Panel(p.name) {
            Text("Up to ${p.limit} employees")
            Text("QAR ${if (me.yearly) p.month * 10 else p.month} / ${if (me.yearly) "year" else "month"}", style = MaterialTheme.typography.headlineSmall)
            Primary(if (p == me.plan) "Selected" else "Choose ${p.name}", p != me.plan) {
                if (me.employees.size > p.limit) toast("You have more employees than this plan allows")
                else update(me.copy(plan = p))
            }
        }
    }
}

@Composable
fun MainActivity.SupportScreen(me: Account?) {
    Panel("Support") {
        Text("Send a chat message or email at any time.")
        Text("Our team replies Sunday to Thursday, 8:00 AM to 5:00 PM (Qatar time).")
        Text(if (teamIsWorking()) "Team is in working hours" else "Outside working hours. We reply on the next working day.", fontWeight = FontWeight.Bold)
    }
    Panel("Live chat") {
        Icon3d(Art.Chat)
        Primary("Start chat") { openChat() }
    }
    Panel("Email") {
        Icon3d(Art.Mail)
        Text(SUPPORT_EMAIL)
        Primary("Send email") { sendEmail("Support" + (me?.let { " - " + it.company } ?: "")) }
    }
}

@Composable
fun MainActivity.ProfileScreen(me: Account, update: (Account) -> Unit, logout: () -> Unit) {
    var staff by rememberSaveable { mutableStateOf(me.staff.toString()) }
    Panel("Company details") {
        listOf("Company" to me.company, "CR number" to me.cr, "Contact person" to me.contact,
            "Phone" to me.phone, "City" to me.city, "Email" to me.email).forEach { (k, v) -> Text("$k: $v") }
        Field("Total number of employees", staff, { staff = it }, KeyboardType.Number)
        Primary("Update") {
            val n = staff.trim().toIntOrNull()
            if (n == null || n < 1) toast("Enter a valid number") else { update(me.copy(staff = n)); toast("Saved") }
        }
    }
    OutlinedButton(logout, Modifier.fillMaxWidth()) { Text("Log out") }
}
