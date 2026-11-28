package ru.college.simpsonslife.ui.house

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import ru.college.simpsonslife.data.model.Mood
import ru.college.simpsonslife.data.model.Role
import kotlin.math.sin

// Внешность героя по роли: свои мультяшные персонажи (рисуются кодом)
private class Look(
    val heightScale: Float,   // рост относительно взрослого
    val skin: Color,
    val hair: Color,
    val top: Color,           // рубашка / платье
    val bottom: Color,        // брюки / шорты / колготки
    val shoes: Color,
    val dress: Boolean = false,
    val shorts: Boolean = false
)

private val Skin = Color(0xFFF6C9A0)
private val SkinDark = Color(0xFFE7B086)

private fun lookFor(role: Role): Look = when (role) {
    Role.FATHER -> Look(1f, Skin, Color(0xFF4E342E), Color(0xFFF5F5F5), Color(0xFF3F51B5), Color(0xFF3E2723))
    Role.MOTHER -> Look(0.96f, Skin, Color(0xFF8D4E2A), Color(0xFF2E9D6B), Color(0xFFF6C9A0), Color(0xFFC62828), dress = true)
    Role.SON -> Look(0.7f, Skin, Color(0xFFD4892E), Color(0xFF1E88E5), Color(0xFF37474F), Color(0xFF263238), shorts = true)
    Role.DAUGHTER -> Look(0.66f, Skin, Color(0xFF5D4037), Color(0xFFAB47BC), Color(0xFFF6C9A0), Color(0xFFF5F5F5), dress = true)
    Role.BABY -> Look(0.42f, Skin, Color(0xFFFFCC80), Color(0xFF81D4FA), Color(0xFF81D4FA), Color(0xFF81D4FA))
    Role.GRANDPA -> Look(0.92f, SkinDark, Color(0xFFE0E0E0), Color(0xFF8D6E63), Color(0xFF616161), Color(0xFF3E2723))
    Role.OTHER -> Look(0.9f, SkinDark, Color(0xFF212121), Color(0xFFFF7043), Color(0xFF455A64), Color(0xFF212121))
}

fun spriteHeightScale(role: Role): Float = lookFor(role).heightScale

// Герой во весь рост. phase — фаза шага (0..1), когда идёт; facingLeft — куда смотрит
@Composable
fun PersonSprite(role: Role, mood: Mood, walking: Boolean, phase: Float, facingLeft: Boolean, modifier: Modifier = Modifier) {
    val look = lookFor(role)
    Canvas(modifier) {
        val flip = if (facingLeft) -1f else 1f
        scale(scaleX = flip, scaleY = 1f, pivot = center) {
            drawPerson(role, look, mood, if (walking) sin(phase * 2 * kotlin.math.PI).toFloat() else 0f)
        }
    }
}

private fun DrawScope.drawPerson(role: Role, look: Look, mood: Mood, swing: Float) {
    val w = size.width
    val h = size.height
    val cx = w / 2
    val outline = Color(0x55000000)
    // Пропорции: голова крупная (мультяшно), у малыша — ещё крупнее
    val headR = if (role == Role.BABY) h * 0.27f else h * 0.15f
    val headCy = headR + h * 0.02f
    val neckY = headCy + headR * 0.9f
    val hipY = if (role == Role.BABY) h * 0.78f else h * 0.62f
    val legLen = h - hipY - h * 0.03f
    val bodyW = if (role == Role.BABY) w * 0.46f else w * 0.40f

    // Тень под ногами
    drawOval(Color(0x33000000), Offset(cx - w * 0.3f, h - h * 0.04f), Size(w * 0.6f, h * 0.05f))

    // Ноги (качаются в разные стороны при ходьбе)
    val step = swing * w * 0.16f
    val legColor = look.bottom
    val legW = w * 0.11f
    listOf(step, -step).forEachIndexed { i, dx ->
        val x = cx + (if (i == 0) -1 else 1) * w * 0.07f
        val footX = x + dx
        drawLine(legColor, Offset(x, hipY), Offset(footX, hipY + legLen), legW, StrokeCap.Round)
        if (look.shorts) drawLine(look.skin, Offset(x + dx * 0.5f, hipY + legLen * 0.45f), Offset(footX, hipY + legLen), legW * 0.85f, StrokeCap.Round)
        drawOval(look.shoes, Offset(footX - legW * 0.6f, hipY + legLen - legW * 0.35f), Size(legW * 1.7f, legW * 0.9f))
    }

    // Руки (качаются противоположно ногам)
    val shoulderY = neckY + h * 0.04f
    val armLen = (hipY - shoulderY) * 0.95f
    val armSwing = -swing * w * 0.12f
    listOf(-1f, 1f).forEach { side ->
        val sx = cx + side * bodyW * 0.48f
        val hand = Offset(sx + side * w * 0.04f + armSwing * side, shoulderY + armLen)
        drawLine(look.top, Offset(sx, shoulderY), hand, w * 0.10f, StrokeCap.Round)
        drawCircle(look.skin, w * 0.055f, hand)
    }

    // Туловище: платье — трапеция, иначе рубашка
    if (look.dress) {
        val hem = hipY + legLen * 0.35f
        val dress = Path().apply {
            moveTo(cx - bodyW * 0.42f, neckY)
            lineTo(cx + bodyW * 0.42f, neckY)
            lineTo(cx + bodyW * 0.75f, hem)
            lineTo(cx - bodyW * 0.75f, hem)
            close()
        }
        drawPath(dress, look.top)
        drawPath(dress, outline, style = Stroke(1.5f))
    } else {
        drawRoundRect(look.top, Offset(cx - bodyW / 2, neckY), Size(bodyW, hipY - neckY + h * 0.03f), CornerRadius(bodyW * 0.3f))
        if (role == Role.FATHER || role == Role.OTHER) {
            drawRect(look.bottom, Offset(cx - bodyW / 2, hipY - h * 0.02f), Size(bodyW, h * 0.05f)) // пояс брюк
        }
        if (role == Role.GRANDPA) { // пуговицы кофты
            repeat(3) { drawCircle(Color(0xFF4E342E), w * 0.02f, Offset(cx, neckY + (hipY - neckY) * (0.25f + it * 0.25f))) }
        }
    }

    // Голова
    val head = Offset(cx, headCy)
    drawHair(role, look, head, headR, back = true)
    drawCircle(look.skin, headR, head)
    drawCircle(outline, headR, head, style = Stroke(1.5f))
    drawCircle(look.skin, headR * 0.22f, Offset(cx - headR * 0.95f, headCy + headR * 0.1f)) // ухо (сзади)
    drawHair(role, look, head, headR, back = false)

    // Лицо смотрит вправо (влево — через зеркало)
    val eyeY = headCy - headR * 0.05f
    listOf(0.15f, 0.55f).forEach { dx ->
        val e = Offset(cx + headR * dx, eyeY)
        drawCircle(Color.White, headR * 0.2f, e)
        drawCircle(Color(0xFF212121), headR * 0.1f, Offset(e.x + headR * 0.05f, e.y))
    }
    if (role == Role.GRANDPA) {
        listOf(0.15f, 0.55f).forEach { dx ->
            drawCircle(Color(0xFF424242), headR * 0.25f, Offset(cx + headR * dx, eyeY), style = Stroke(2f))
        }
    }
    // Нос
    drawCircle(look.skin, headR * 0.14f, Offset(cx + headR * 0.85f, headCy + headR * 0.15f))
    drawCircle(outline, headR * 0.14f, Offset(cx + headR * 0.85f, headCy + headR * 0.15f), style = Stroke(1f))
    // Рот по настроению
    val mouthY = headCy + headR * 0.5f
    val mouth = Path().apply {
        moveTo(cx + headR * 0.1f, mouthY)
        val curve = when (mood) {
            Mood.GREAT -> headR * 0.3f
            Mood.OK -> headR * 0.12f
            Mood.BAD -> -headR * 0.1f
            Mood.AWFUL -> -headR * 0.25f
        }
        quadraticTo(cx + headR * 0.35f, mouthY + curve, cx + headR * 0.6f, mouthY)
    }
    drawPath(mouth, Color(0xFF6D2C1E), style = Stroke(2.2f, cap = StrokeCap.Round))
    if (role == Role.BABY) { // соска
        drawCircle(Color(0xFFE91E63), headR * 0.16f, Offset(cx + headR * 0.4f, mouthY))
        drawCircle(Color(0xFFFFF59D), headR * 0.08f, Offset(cx + headR * 0.4f, mouthY))
    }
    if (role == Role.FATHER) { // щетина
        drawArc(
            Color(0x338D6E63), 20f, 140f, false,
            Offset(cx - headR * 0.2f, headCy), Size(headR * 1.1f, headR * 0.9f)
        )
    }
}

// Причёски: back — то, что за головой (хвост, косички), иначе — на макушке
private fun DrawScope.drawHair(role: Role, look: Look, head: Offset, r: Float, back: Boolean) {
    val c = look.hair
    when (role) {
        Role.FATHER -> if (!back) {
            drawArc(c, 180f, 180f, true, Offset(head.x - r, head.y - r), Size(r * 2, r * 1.1f))
        }
        Role.MOTHER -> if (back) {
            // Длинные волосы и хвост за спиной
            drawRoundRect(c, Offset(head.x - r * 1.15f, head.y - r * 0.3f), Size(r * 1.2f, r * 2.1f), CornerRadius(r * 0.5f))
        } else {
            drawArc(c, 170f, 200f, true, Offset(head.x - r * 1.05f, head.y - r * 1.1f), Size(r * 2.1f, r * 1.4f))
        }
        Role.SON -> if (!back) {
            // Лохматая чёлка — несколько прядей
            drawArc(c, 180f, 180f, true, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2, r * 1.2f))
            repeat(4) { i ->
                val x = head.x - r * 0.6f + i * r * 0.45f
                drawCircle(c, r * 0.28f, Offset(x, head.y - r * 0.75f))
            }
        }
        Role.DAUGHTER -> if (back) {
            // Два хвостика по бокам
            drawCircle(c, r * 0.38f, Offset(head.x - r * 1.05f, head.y - r * 0.1f))
            drawCircle(c, r * 0.38f, Offset(head.x + r * 1.05f, head.y - r * 0.1f))
        } else {
            drawArc(c, 180f, 180f, true, Offset(head.x - r, head.y - r), Size(r * 2, r * 1.15f))
            drawCircle(Color(0xFFE91E63), r * 0.14f, Offset(head.x + r * 0.7f, head.y - r * 0.6f)) // заколка
        }
        Role.BABY -> if (!back) {
            // Один завиток на макушке
            drawArc(c, 200f, 260f, false, Offset(head.x - r * 0.2f, head.y - r * 1.25f), Size(r * 0.45f, r * 0.45f), style = Stroke(3f))
        }
        Role.GRANDPA -> if (!back) {
            // Седина по бокам, лысина сверху
            drawCircle(c, r * 0.35f, Offset(head.x - r * 0.8f, head.y - r * 0.2f))
            drawCircle(c, r * 0.25f, Offset(head.x + r * 0.75f, head.y - r * 0.45f))
        }
        Role.OTHER -> if (!back) {
            // Кепка
            drawArc(c, 180f, 180f, true, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2, r * 1.1f))
            drawRoundRect(c, Offset(head.x, head.y - r * 0.55f), Size(r * 1.2f, r * 0.22f), CornerRadius(r * 0.1f))
        }
    }
}
