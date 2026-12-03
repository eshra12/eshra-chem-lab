package com.eshra.chemlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

private val Ink = Color(0xFF142B3B)
private val Teal = Color(0xFF087E8B)
private val Pale = Color(0xFFF2F7F8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { ChemApp() } }
    }
}

@Composable
fun ChemApp() {
    var token by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var page by remember { mutableStateOf("home") }
    val scope = rememberCoroutineScope()

    Surface(Modifier.fillMaxSize(), color = Pale) {
        if (token == null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("🧪", fontSize = 54.sp)
                Text("ESHRA CHEM LAB", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                Text("معملك الكيميائي الافتراضي", color = Teal, fontSize = 16.sp)
                Spacer(Modifier.height(28.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (isSignUp) "إنشاء حساب جديد" else "تسجيل الدخول", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink)
                        if (isSignUp) OutlinedTextField(fullName, { fullName = it }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(email, { email = it }, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(password, { password = it }, label = { Text("كلمة المرور") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                        Button(
                            onClick = {
                                if (email.isBlank() || password.length < 6 || (isSignUp && fullName.isBlank())) {
                                    message = "أكمل البيانات، وكلمة المرور 6 أحرف على الأقل."
                                } else {
                                    busy = true; message = ""
                                    scope.launch {
                                        try {
                                            val result = withContext(Dispatchers.IO) {
                                                if (isSignUp) SupabaseApi.signUp(email.trim(), password, fullName.trim())
                                                else SupabaseApi.signIn(email.trim(), password)
                                            }
                                            token = result.token
                                            message = "أهلاً بك!"
                                        } catch (e: Exception) { message = e.message ?: "تعذر الاتصال" }
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Teal)
                        ) { Text(if (busy) "جاري الاتصال..." else if (isSignUp) "إنشاء الحساب" else "دخول") }
                        TextButton(onClick = { isSignUp = !isSignUp; message = "" }) {
                            Text(if (isSignUp) "لديك حساب؟ سجل الدخول" else "إنشاء حساب جديد")
                        }
                        if (message.isNotBlank()) Text(message, color = if (message.contains("أهلاً")) Teal else Color(0xFFB3261E))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("التجارب محاكاة تعليمية رقمية فقط.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().background(Ink).padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ESHRA CHEM LAB", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text("المعمل الكيميائي الافتراضي", color = Color(0xFFB9DDE0), fontSize = 12.sp)
                    }
                    TextButton(onClick = { token = null; password = "" }) { Text("خروج", color = Color.White) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
                    Text("مرحباً بك في المعمل 👋", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("اختر تجربة تعليمية لعرض المحاكاة وشرح النواتج.", color = Color.DarkGray)
                    Spacer(Modifier.height(18.dp))
                    LabCard("🧪", "التجارب التفاعلية", "تجارب تعليمية مصممة للمحاكاة الرقمية") { page = "experiments" }
                    LabCard("⚛️", "الجدول الدوري", "استكشف العناصر ورموزها وخصائصها") { page = "periodic" }
                    LabCard("📚", "مكتبة الكيمياء", "مفاهيم ومصطلحات كيميائية مبسطة") { page = "library" }
                    LabCard("⭐", "الباقات والاشتراكات", "مجاني، طالب، ومعلم") { page = "plans" }
                    when (page) {
                        "experiments" -> {
                            Spacer(Modifier.height(12.dp))
                            Text("تجارب تجريبية", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                            ExperimentCard("التعادل الحمضي القاعدي", "محاكاة تعليمية لتكوّن الماء والملح من تفاعل حمض وقاعدة.", "HCl + NaOH → NaCl + H₂O")
                            ExperimentCard("تكوّن راسب", "شاهد كيف يمكن أن ينتج مركب قليل الذوبان في المحلول.", "Ag⁺ + Cl⁻ → AgCl(s)")
                            Text("ملاحظة: هذه بطاقات عرض تعليمية في الإصدار الأول؛ ربط التجارب الفعلية وتسجيل استهلاك التجربة من قاعدة البيانات سيتم في المرحلة التالية.", color = Color.Gray, fontSize = 12.sp)
                        }
                        "periodic" -> InfoPanel("الجدول الدوري", "سيتم إدراج العناصر الـ118 مع العدد الذري والرمز والكتلة والتصنيف في تحديث مكتبة المحتوى.")
                        "library" -> InfoPanel("مكتبة الكيمياء", "محتوى تعليمي منظم: الذرات، الروابط، الأحماض والقواعد، الأملاح، الأكسدة والاختزال والكيمياء العضوية.")
                        "plans" -> InfoPanel("الباقات", "المجاني: تجربتان. الطالب: مكتبة وتجارب موسعة. المعلم: مزايا الطالب مع أدوات إعداد ومشاركة الأنشطة. الأسعار والمدة ستدار من لوحة المالك.")
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color.White).padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { page = "home" }) { Text("الرئيسية") }
                    TextButton(onClick = { page = "experiments" }) { Text("المعمل") }
                    TextButton(onClick = { page = "plans" }) { Text("الباقات") }
                }
            }
        }
    }
}

@Composable
private fun LabCard(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(subtitle, color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ExperimentCard(title: String, description: String, equation: String) {
    Card(Modifier.fillMaxWidth().padding(vertical = 7.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(description, color = Color.DarkGray)
            Spacer(Modifier.height(8.dp))
            Text(equation, color = Teal, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("محاكاة مرئية قيد التطوير", color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InfoPanel(title: String, body: String) {
    Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(body, color = Color.DarkGray)
        }
    }
}
