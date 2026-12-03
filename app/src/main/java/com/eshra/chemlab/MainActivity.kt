package com.eshra.chemlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Navy = Color(0xFF17324D)
private val Teal = Color(0xFF087E8B)
private val Bg = Color(0xFFF3F7FA)
private val White = Color.White

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme { ChemLabApp() } } }
}

@Composable
private fun ChemLabApp() {
    var session by remember { mutableStateOf<SupabaseApi.Session?>(null) }
    var profile by remember { mutableStateOf(JSONObject()) }
    var page by remember { mutableStateOf("home") }
    var experiments by remember { mutableStateOf(JSONArray()) }
    var plans by remember { mutableStateOf(JSONArray()) }
    var history by remember { mutableStateOf(JSONArray()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var selectedExperiment by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh(s: SupabaseApi.Session) {
        loading = true
        scope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    listOf(SupabaseApi.profile(s.accessToken), SupabaseApi.experiments(s.accessToken), SupabaseApi.plans(s.accessToken), SupabaseApi.history(s.accessToken))
                }
                profile = data[0] as JSONObject; experiments = data[1] as JSONArray; plans = data[2] as JSONArray; history = data[3] as JSONArray
            } catch (e: Exception) { message = e.message ?: "تعذر تحميل البيانات" }
            loading = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        if (session == null) AuthScreen { s -> session = s; refresh(s) }
        else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("ESHRA CHEM LAB", color = White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp); Text("معملك الكيميائي الافتراضي", color = Color(0xFFBDE7E8), fontSize = 12.sp) }
                    TextButton(onClick = { session = null; selectedExperiment = null; page = "home" }) { Text("خروج", color = White) }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                if (selectedExperiment != null) SimulationScreen(selectedExperiment!!) { selectedExperiment = null }
                else when (page) {
                    "experiments" -> ExperimentsScreen(experiments, loading, onRun = { exp ->
                        val s = session!!; loading = true; message = ""
                        scope.launch { try { val result = withContext(Dispatchers.IO) { SupabaseApi.runExperiment(s.accessToken, exp.getString("id")) }; selectedExperiment = exp.put("simulation_result", result); history = withContext(Dispatchers.IO) { SupabaseApi.history(s.accessToken) } }
                            catch (e: Exception) { message = e.message ?: "تعذر تشغيل التجربة" }; loading = false }
                    })
                    "plans" -> PlansScreen(plans)
                    "history" -> HistoryScreen(history)
                    "periodic" -> PeriodicScreen()
                    "teacher" -> TeacherScreen(session!!, profile.optString("role"))
                    else -> HomeScreen(profile, experiments.length(), history.length(), message, onNavigate = { page = it })
                }
                }
                if (message.isNotBlank() && page != "home") Text(message, Modifier.fillMaxWidth().padding(10.dp), color = Color(0xFFB3261E))
                NavigationBar(containerColor = White) {
                    NavItem("الرئيسية", "home", page) { page = it }
                    NavItem("المعمل", "experiments", page) { page = it }
                    NavItem("السجل", "history", page) { page = it }
                    NavItem("الباقات", "plans", page) { page = it }
                    NavItem("المعلم", "teacher", page) { page = it }
                }
            }
        }
    }
}

@Composable private fun NavItem(label: String, key: String, current: String, click: (String) -> Unit) { TextButton(onClick = { click(key) }) { Text(label, color = if (current == key) Teal else Color.Gray) } }

@Composable private fun AuthScreen(onLogin: (SupabaseApi.Session) -> Unit) {
    var signup by remember { mutableStateOf(false) }; var name by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🧪", fontSize = 54.sp); Text("ESHRA CHEM LAB", fontSize = 27.sp, color = Navy, fontWeight = FontWeight.ExtraBold); Text("اكتشف الكيمياء بالمحاكاة", color = Teal)
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(22.dp)) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if(signup) "إنشاء حساب" else "تسجيل الدخول", color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if(signup) OutlinedTextField(name,{name=it},label={Text("الاسم الكامل")},modifier=Modifier.fillMaxWidth(),singleLine=true)
            OutlinedTextField(email,{email=it},label={Text("البريد الإلكتروني")},modifier=Modifier.fillMaxWidth(),singleLine=true)
            OutlinedTextField(pass,{pass=it},label={Text("كلمة المرور (6 أحرف على الأقل)")},modifier=Modifier.fillMaxWidth(),singleLine=true,visualTransformation=PasswordVisualTransformation())
            Button(onClick={ if(email.isBlank() || pass.length<6 || (signup && name.isBlank())) error="أكمل البيانات بشكل صحيح" else { busy=true; error=""; scope.launch { try { val s=withContext(Dispatchers.IO){if(signup) SupabaseApi.signUp(email.trim(),pass,name.trim()) else SupabaseApi.signIn(email.trim(),pass)}; onLogin(s) } catch(e:Exception){error=e.message?:"تعذر الاتصال"}; busy=false } } },enabled=!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Teal)) { Text(if(busy) "جاري الاتصال..." else if(signup) "إنشاء الحساب" else "دخول") }
            TextButton(onClick={signup=!signup;error=""}) { Text(if(signup) "لديك حساب؟ سجل الدخول" else "إنشاء حساب جديد") }
            if(error.isNotBlank()) Text(error,color=Color(0xFFB3261E),fontSize=12.sp)
        } }
        Spacer(Modifier.height(12.dp)); Text("محاكاة تعليمية رقمية فقط وليست إرشادات لتنفيذ تجارب منزلية.",fontSize=11.sp,color=Color.Gray)
    }
}

@Composable private fun HomeScreen(profile: JSONObject, expCount: Int, historyCount: Int, message: String, onNavigate:(String)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { Text("أهلاً ${profile.optString("full_name", "بك")} 👋", fontSize=24.sp, fontWeight=FontWeight.Bold, color=Navy); Text("ابدأ رحلة استكشاف الكيمياء", color=Color.DarkGray) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { StatCard("التجارب المتاحة", expCount.toString(), Modifier.weight(1f)); StatCard("تجاربك السابقة", historyCount.toString(), Modifier.weight(1f)) } }
        item { FeatureCard("⚗️", "المعمل التفاعلي", "شغّل المحاكاة وتعرّف على النواتج", "experiments", onNavigate) }
        item { FeatureCard("📖", "مكتبة العناصر", "الجدول الدوري ومعلومات العناصر", "periodic", onNavigate) }
        item { FeatureCard("📜", "سجل التجارب", "راجع التجارب التي نفذتها", "history", onNavigate) }
        item { FeatureCard("💳", "الاشتراكات", "استعرض باقات الطالب والمعلم", "plans", onNavigate) }
        item { FeatureCard("👩‍🏫", "أدوات المعلم", "المجموعات ومشاركة الأنشطة", "teacher", onNavigate) }
        if(message.isNotBlank()) item { Text(message,color=Color(0xFFB3261E)) }
    }
}
@Composable private fun SimulationScreen(exp: JSONObject, onBack: () -> Unit) { VirtualLabScreen(exp, onBack) }

@Composable private fun ExperimentsScreen(data:JSONArray,loading:Boolean,onRun:(JSONObject)->Unit){
    val list=(0 until data.length()).map{data.getJSONObject(it)}
    LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text("التجارب التفاعلية",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Navy);Text("التشغيل يسجل استخدامك وفق باقتك",color=Color.Gray)}
        if(list.isEmpty()) item{InfoCard("لا توجد تجارب منشورة بعد","أضف التجارب من لوحة تحكم المالك بعد إعداد قاعدة البيانات.")}
        items(list){e->Card(colors=CardDefaults.cardColors(containerColor=White)){Column(Modifier.padding(16.dp)){Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){Text(e.optString("title"),fontWeight=FontWeight.Bold,color=Navy,fontSize=17.sp);if(e.optBoolean("is_premium")) Text("مدفوعة",color=Teal,fontSize=11.sp)};Text(e.optString("description"),color=Color.DarkGray);Text(e.optString("equation"),color=Teal,fontWeight=FontWeight.Bold);Text("المستوى: ${e.optString("level","مبتدئ")}",fontSize=11.sp,color=Color.Gray);Button(onClick={onRun(e)},enabled=!loading,colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text(if(loading)"جاري التشغيل" else "ابدأ المحاكاة")}}}}
    }
}
@Composable private fun PlansScreen(plans:JSONArray){val list=(0 until plans.length()).map{plans.getJSONObject(it)};LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text("الباقات والاشتراكات",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Navy);Text("الاشتراك المدفوع يحتاج تفعيلًا من الإدارة بعد الدفع.",color=Color.Gray)};items(list){p->Card(colors=CardDefaults.cardColors(containerColor=White)){Column(Modifier.padding(16.dp)){Text(p.optString("name"),fontSize=19.sp,fontWeight=FontWeight.Bold,color=Navy);Text("${p.optInt("price_egp")} جنيه / ${p.optInt("duration_days")} يوم",color=Teal,fontWeight=FontWeight.Bold);Text(p.optString("description"));Text(p.optJSONArray("features")?.toString()?:"",fontSize=12.sp,color=Color.Gray)}}}}}
@Composable private fun HistoryScreen(history:JSONArray){val list=(0 until history.length()).map{history.getJSONObject(it)};LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){item{Text("سجل التجارب",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Navy)};if(list.isEmpty())item{InfoCard("السجل فارغ","ستظهر هنا التجارب التي تشغلها.")};items(list){h->InfoCard(h.optJSONObject("experiments")?.optString("title")?:"تجربة كيميائية",h.optString("result_summary"))}}}
@Composable private fun PeriodicScreen(){val elements=listOf("H — هيدروجين — 1","He — هيليوم — 2","Li — ليثيوم — 3","C — كربون — 6","N — نيتروجين — 7","O — أكسجين — 8","Na — صوديوم — 11","Mg — مغنيسيوم — 12","Al — ألومنيوم — 13","Cl — كلور — 17","Fe — حديد — 26","Cu — نحاس — 29","Ag — فضة — 47","Au — ذهب — 79");LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){item{Text("دليل العناصر",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Navy);Text("قائمة مختصرة — يمكن للمالك توسيع المحتوى من قاعدة البيانات لاحقًا.",color=Color.Gray)};items(elements){InfoCard(it,"عنصر كيميائي — افتح المرجع الدراسي لمعرفة تفاصيله وخصائصه.")}}}
@Composable private fun TeacherScreen(session: SupabaseApi.Session, role:String){
    var groupName by remember { mutableStateOf("") }; var joinCode by remember { mutableStateOf("") }; var groups by remember { mutableStateOf(JSONArray()) }; var note by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; val scope= rememberCoroutineScope()
    fun reload(){scope.launch{try{groups=withContext(Dispatchers.IO){SupabaseApi.teacherGroups(session.accessToken,session.userId)}}catch(e:Exception){note=e.message?:"تعذر تحميل المجموعات"}}}
    LaunchedEffect(role){if(role=="teacher"||role=="owner")reload()}
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("مساحة المعلم",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Navy)
        if(role!="teacher" && role!="owner") InfoCard("مزايا المعلم","هذه الأدوات متاحة لحسابات المعلمين بعد تفعيل باقة المعلم من لوحة المالك.")
        else {
            Text("إنشاء مجموعة طلاب",fontWeight=FontWeight.Bold,color=Navy)
            OutlinedTextField(groupName,{groupName=it},label={Text("اسم المجموعة")},modifier=Modifier.fillMaxWidth())
            Button(enabled=!busy && groupName.isNotBlank(),onClick={busy=true;scope.launch{try{withContext(Dispatchers.IO){SupabaseApi.createTeacherGroup(session.accessToken,session.userId,groupName.trim())};groupName="";note="تم إنشاء المجموعة";reload()}catch(e:Exception){note=e.message?:"تعذر الإنشاء"};busy=false}},colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text("إنشاء مجموعة")}
            Divider()
            Text("الانضمام إلى مجموعة بكود",fontWeight=FontWeight.Bold,color=Navy)
            OutlinedTextField(joinCode,{joinCode=it},label={Text("كود المجموعة")},modifier=Modifier.fillMaxWidth())
            Button(enabled=!busy && joinCode.isNotBlank(),onClick={busy=true;scope.launch{try{withContext(Dispatchers.IO){SupabaseApi.joinTeacherGroup(session.accessToken,joinCode.trim())};note="تم الانضمام للمجموعة";joinCode=""}catch(e:Exception){note=e.message?:"تعذر الانضمام"};busy=false}},colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text("انضمام")}
            Text("مجموعاتي",fontWeight=FontWeight.Bold,color=Navy)
            for(i in 0 until groups.length()){val g=groups.getJSONObject(i);InfoCard(g.optString("name"),"كود الانضمام: ${g.optString("join_code")}")}
            if(note.isNotBlank())Text(note,color=Teal)
            InfoCard("الأنشطة والنتائج","إنشاء واجبات ومتابعة درجات الطلاب يحتاج واجهة إدارة الأنشطة وربط نتائج الاختبارات، وسيتم توسيعها على نفس قاعدة البيانات.")
        }
    }
}
@Composable private fun InfoCard(title:String,body:String){Card(colors=CardDefaults.cardColors(containerColor=White),shape=RoundedCornerShape(16.dp)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text(title,fontWeight=FontWeight.Bold,color=Navy);Text(body,color=Color.DarkGray,fontSize=13.sp)}}}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                value,
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Teal
            )
            Text(title, fontSize = 12.sp, color = Color.DarkGray)
        }
    }
}

@Composable
private fun FeatureCard(
    icon: String,
    title: String,
    description: String,
    destination: String,
    onNavigate: (String) -> Unit
) {
    Card(
        onClick = { onNavigate(destination) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = White)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(icon, fontSize = 30.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )
                Text(
                    description,
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
            }
            Text("‹", fontSize = 25.sp, color = Teal)
        }
    }
}
