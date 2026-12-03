package com.eshra.chemlab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.random.Random

private data class LabReagent(
    val id: String,
    val name: String,
    val formula: String,
    val tint: Color,
    val note: String
)

private val labReagents = listOf(
    LabReagent("acid", "محلول حمضي افتراضي", "HCl", Color(0xFFB9DDF4), "يمثل محلولًا حمضيًا في النموذج التعليمي."),
    LabReagent("base", "محلول قاعدي افتراضي", "NaOH", Color(0xFFD7E8FA), "يمثل محلولًا قاعديًا في النموذج التعليمي."),
    LabReagent("indicator", "دليل لوني", "Indicator", Color(0xFFB9A0E8), "يتغير لونه حسب حالة النموذج."),
    LabReagent("copper", "محلول كبريتات النحاس", "CuSO₄", Color(0xFF2797D2), "لون أزرق مميز في العرض الافتراضي."),
    LabReagent("silver", "محلول نترات الفضة", "AgNO₃", Color(0xFFE7EDF3), "محلول شفاف في النموذج."),
    LabReagent("chloride", "محلول كلوريد الصوديوم", "NaCl", Color(0xFFDCE8F0), "محلول شفاف في النموذج.")
)

@Composable
fun VirtualLabScreen(exp: JSONObject, onBack: () -> Unit) {
    var selected by remember { mutableStateOf<LabReagent?>(null) }
    var first by remember { mutableStateOf<LabReagent?>(null) }
    var second by remember { mutableStateOf<LabReagent?>(null) }
    var poured by remember { mutableStateOf(false) }
    var reaction by remember { mutableStateOf(false) }
    var resultTitle by remember { mutableStateOf("الكأس جاهز") }
    var resultText by remember { mutableStateOf("اختر مادة من القائمة ثم اضغط «أضف إلى الكأس».") }
    var equation by remember { mutableStateOf(exp.optString("equation", "اختر المواد لبدء النموذج")) }
    var bubblesOn by remember { mutableStateOf(false) }

    val targetColor = when {
        !poured -> Color(0xFFEAF5FA)
        reaction && first?.id == "acid" && second?.id == "base" ||
            reaction && first?.id == "base" && second?.id == "acid" -> Color(0xFF75C9A5)
        reaction && setOf(first?.id, second?.id) == setOf("copper", "base") -> Color(0xFF68B6C8)
        reaction && setOf(first?.id, second?.id) == setOf("silver", "chloride") -> Color(0xFFE8EDF2)
        first != null -> first!!.tint
        else -> Color(0xFFEAF5FA)
    }
    val liquidColor by animateColorAsState(targetColor, tween(900, easing = FastOutSlowInEasing), label = "liquid")
    val infinite = rememberInfiniteTransition(label = "bubbles")
    val bubblePhase by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "bubble phase"
    )

    fun addSelected() {
        val item = selected ?: return
        if (first == null) {
            first = item
            poured = true
            resultTitle = "تمت إضافة ${item.name}"
            resultText = "أضفت ${item.formula} إلى الكأس. اختر مادة ثانية لمشاهدة التفاعل التعليمي."
        } else if (second == null) {
            second = item
            poured = true
            reaction = true
            bubblesOn = true
            when (setOf(first!!.id, item.id)) {
                setOf("acid", "base") -> {
                    equation = "HCl + NaOH → NaCl + H₂O"
                    resultTitle = "نموذج التعادل"
                    resultText = "يتحول لون الدليل في المحاكاة إلى الأخضر لتمثيل الوصول إلى حالة تعادل تقريبية. هذا تمثيل بصري تعليمي وليس قياسًا فعليًا للـ pH."
                }
                setOf("copper", "base") -> {
                    equation = "CuSO₄ + 2NaOH → Cu(OH)₂ + Na₂SO₄"
                    resultTitle = "نموذج تكوّن راسب"
                    resultText = "يظهر في الكأس لون عكر ورواسب زرقاء في النموذج لتمثيل تكوّن هيدروكسيد النحاس."
                }
                setOf("silver", "chloride") -> {
                    equation = "AgNO₃ + NaCl → AgCl↓ + NaNO₃"
                    resultTitle = "نموذج تكوّن راسب"
                    resultText = "يظهر راسب فاتح اللون في النموذج لتمثيل تكوّن كلوريد الفضة."
                }
                else -> {
                    equation = "${first!!.formula} + ${item.formula}"
                    resultTitle = "تم خلط المادتين في النموذج"
                    resultText = "لا توجد قاعدة تفاعل مضافة لهذا الزوج في النسخة الحالية؛ لذلك نعرض الخلط بصريًا دون اختراع ناتج كيميائي."
                }
            }
        } else {
            resultTitle = "الكأس ممتلئ بمواد النموذج"
            resultText = "اضغط «إفراغ الكأس» لبدء محاكاة جديدة."
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF2F6FA)).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("← رجوع", color = Color(0xFF167D89)) }
            Column(horizontalAlignment = Alignment.End) {
                Text("VIRTUAL LAB", color = Color(0xFF167D89), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                Text("المعمل التفاعلي", color = Color(0xFF18344D), fontWeight = FontWeight.Bold, fontSize = 21.sp)
            }
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(exp.optString("title", "تجربة كيميائية"), color = Color(0xFF18344D), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("اختر المواد وشاهد التغير داخل الوعاء", color = Color.Gray, fontSize = 12.sp)
                    }
                    Surface(color = Color(0xFFE7F4F4), shape = RoundedCornerShape(12.dp)) {
                        Text("2D", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Color(0xFF167D89), fontWeight = FontWeight.Bold)
                    }
                }

                Canvas(Modifier.fillMaxWidth().height(260.dp)) {
                    val w = size.width
                    val h = size.height
                    // Soft laboratory background
                    drawRoundRect(Color(0xFFF5F9FC), Offset(0f, 0f), Size(w, h), androidx.compose.ui.geometry.CornerRadius(24f))
                    // Bench
                    drawRoundRect(Color(0xFFDCE6EC), Offset(w * .06f, h * .83f), Size(w * .88f, h * .09f), androidx.compose.ui.geometry.CornerRadius(16f))
                    // Beaker body
                    val left = w * .34f
                    val right = w * .66f
                    val top = h * .18f
                    val bottom = h * .82f
                    val body = Path().apply {
                        moveTo(left, top)
                        lineTo(left + 8f, bottom - 10f)
                        quadraticTo(left + 12f, bottom, w * .5f, bottom)
                        quadraticTo(right - 12f, bottom, right - 8f, bottom - 10f)
                        lineTo(right, top)
                    }
                    drawPath(body, Color(0xFF9DB6C6), style = Stroke(width = 7f))
                    drawLine(Color(0xFF9DB6C6), Offset(left - 10f, top), Offset(right + 10f, top), 7f, cap = StrokeCap.Round)
                    // Liquid
                    if (poured) {
                        val liquidTop = h * .48f
                        drawRoundRect(
                            Brush.verticalGradient(listOf(liquidColor.copy(alpha = .62f), liquidColor.copy(alpha = .92f))),
                            Offset(left + 12f, liquidTop),
                            Size(right - left - 24f, bottom - liquidTop - 12f),
                            androidx.compose.ui.geometry.CornerRadius(12f)
                        )
                        drawOval(liquidColor.copy(alpha = .78f), Offset(left + 12f, liquidTop - 5f), Size(right - left - 24f, 18f))
                    }
                    // Glass shine
                    drawLine(Color.White.copy(alpha = .85f), Offset(left + 18f, top + 25f), Offset(left + 22f, bottom - 35f), 5f, cap = StrokeCap.Round)
                    // Bubbles / suspended particles
                    if (bubblesOn) {
                        repeat(9) { i ->
                            val x = left + 28f + ((i * 31f) % (right - left - 56f))
                            val yBase = bottom - 35f - ((i * 19f) % 95f)
                            val rise = bubblePhase * 34f
                            drawCircle(Color.White.copy(alpha = .72f), 3.5f + (i % 3) * 1.5f, Offset(x, yBase - rise))
                        }
                    }
                    // Precipitate bed
                    if (reaction && (setOf(first?.id, second?.id) == setOf("copper", "base") ||
                                setOf(first?.id, second?.id) == setOf("silver", "chloride"))) {
                        repeat(35) { i ->
                            val x = left + 20f + Random(i).nextFloat() * (right - left - 40f)
                            val y = bottom - 22f - Random(i + 80).nextFloat() * 27f
                            drawCircle(if (first?.id == "copper" || second?.id == "copper") Color(0xFF2A83B7) else Color(0xFFF8FAFC), 2.5f, Offset(x, y))
                        }
                    }
                }
                Text("المواد داخل الكأس: ${listOfNotNull(first?.formula, second?.formula).joinToString(" + ").ifBlank { "لا توجد مواد بعد" }}", color = Color(0xFF526879), fontSize = 12.sp)
            }
        }

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("خزانة المواد", color = Color(0xFF18344D), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("اختر مادة أولى ثم مادة ثانية. الإضافة هنا محاكاة رقمية فقط.", color = Color.Gray, fontSize = 12.sp)
                labReagents.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { reagent ->
                            val active = selected?.id == reagent.id
                            Card(
                                Modifier.weight(1f).clickable { selected = reagent },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = if (active) Color(0xFFE4F4F3) else Color(0xFFF5F8FA)),
                                border = if (active) androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF16828D)) else null
                            ) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(18.dp).background(reagent.tint, RoundedCornerShape(6.dp)))
                                    Column(Modifier.weight(1f)) {
                                        Text(reagent.name, color = Color(0xFF18344D), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(reagent.formula, color = Color(0xFF16828D), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text(selected?.note ?: "لم يتم اختيار مادة بعد.", color = Color.Gray, fontSize = 11.sp)
                Button(
                    onClick = { addSelected() },
                    enabled = selected != null && second == null,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF167D89))
                ) { Text(if (first == null) "أضف المادة إلى الكأس" else "أضف المادة الثانية وشاهد التفاعل") }
                OutlinedButton(
                    onClick = {
                        first = null; second = null; selected = null; poured = false; reaction = false; bubblesOn = false
                        equation = exp.optString("equation", "اختر المواد لبدء النموذج")
                        resultTitle = "الكأس جاهز"
                        resultText = "اختر مادة من القائمة ثم اضغط «أضف إلى الكأس»."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("إفراغ الكأس وبدء تجربة جديدة") }
            }
        }

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("المعادلة / النموذج", color = Color.Gray, fontSize = 12.sp)
                Text(equation, color = Color(0xFF167D89), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Divider()
                Text(resultTitle, color = Color(0xFF18344D), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(resultText, color = Color(0xFF526879), fontSize = 13.sp, lineHeight = 20.sp)
            }
        }
        Text("تنبيه: هذه محاكاة تعليمية بصرية، وليست تعليمات لإجراء تفاعلات أو التعامل مع مواد كيميائية حقيقية.", color = Color(0xFF9A5A32), fontSize = 11.sp)
    }
}
