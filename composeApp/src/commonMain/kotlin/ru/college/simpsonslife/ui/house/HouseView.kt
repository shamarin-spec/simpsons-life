package ru.college.simpsonslife.ui.house

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.mood
import ru.college.simpsonslife.data.model.urgentWarning
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.SimpsonsYellow

// Палитра дома (своя, мультяшная)
private val Sky = Color(0xFF8FD8FF)
private val SkyLow = Color(0xFFD5F1FF)
private val Grass = Color(0xFF6CC24A)
private val Roof = Color(0xFFB5523B)
private val RoofDark = Color(0xFF8C3A28)
private val Wall = Color(0xFFFFD9A8)
private val FloorWood = Color(0xFF8B5E3C)
private val Kitchen = Color(0xFFFFF3C4)
private val Living = Color(0xFFD9F0D3)
private val Hall = Color(0xFFF3E1CF)
private val Bath = Color(0xFFCDEBF5)
private val Bedroom = Color(0xFFE6D9F2)
private val KidsRoom = Color(0xFFFFE0EC)
private val Door = Color(0xFF7A4A2A)
private val Window = Color(0xFFBFE9FF)

private val FIGURE = 60.dp // рост взрослого героя

// 2D-дом в разрезе: комнаты, мебель и жители, которые по нему ходят. Нажатие на жителя — выбор.
@Composable
fun HouseView(
    scene: HouseScene,
    characters: List<CharacterDto>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.45f)
            .clip(RoundedCornerShape(20.dp))
    ) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) { drawHouse() }

        // Подписи комнат и мебель (эмодзи поверх рисунка)
        RoomLabel(stringResource(Res.string.room_bath), 0.05f, 0.215f, w, h)
        RoomLabel(stringResource(Res.string.room_bedroom), 0.345f, 0.215f, w, h)
        RoomLabel(stringResource(Res.string.room_kids), 0.665f, 0.215f, w, h)
        RoomLabel(stringResource(Res.string.room_kitchen), 0.05f, 0.585f, w, h)
        RoomLabel(stringResource(Res.string.room_living), 0.385f, 0.585f, w, h)
        Furniture.entries.forEach { item -> FurnitureItem(item, w, h) }

        // Жители: сначала дальние (верхний этаж), выбранный — поверх остальных
        characters.sortedBy { it.id == selectedId }.forEach { character ->
            val walker = scene.walkers[character.id] ?: return@forEach
            Resident(character, walker, character.id == selectedId, w, h, onClick = { onSelect(character.id) })
        }
    }
}

// Мебель: эмодзи, место по x и этаж, размер
private enum class Furniture(val emoji: String, val x: Float, val floor: Floor, val size: Int) {
    STOVE("🍳", 0.08f, Floor.GROUND, 26),
    FRIDGE("🧊", 0.16f, Floor.GROUND, 22),
    TABLE("🍽️", 0.25f, Floor.GROUND, 24),
    COUCH("🛋️", 0.47f, Floor.GROUND, 34),
    TV("📺", 0.63f, Floor.GROUND, 28),
    PLANT("🪴", 0.39f, Floor.GROUND, 22),
    PHONE("☎️", 0.72f, Floor.GROUND, 18),
    BATH("🛁", 0.09f, Floor.UPPER, 30),
    MIRROR("🪞", 0.24f, Floor.UPPER, 22),
    BED("🛏️", 0.48f, Floor.UPPER, 34),
    LAMP("🪔", 0.58f, Floor.UPPER, 18),
    TOYS("🧸", 0.69f, Floor.UPPER, 22),
    KIDS_BED("🛏️", 0.79f, Floor.UPPER, 28),
    DESK("📚", 0.89f, Floor.UPPER, 22)
}

@Composable
private fun FurnitureItem(item: Furniture, w: Dp, h: Dp) {
    val size = item.size.dp
    Text(
        text = item.emoji,
        fontSize = item.size.sp * 0.8f,
        modifier = Modifier
            .offset(x = w * item.x - size / 2, y = h * item.floor.y - size)
            .size(size)
            .wrapContentSize(Alignment.BottomCenter)
    )
}

@Composable
private fun RoomLabel(text: String, x: Float, y: Float, w: Dp, h: Dp) {
    Text(
        text = text,
        fontSize = 10.sp,
        color = Color(0x99000000),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.offset(x = w * x, y = h * y)
    )
}

@Composable
private fun Resident(character: CharacterDto, walker: Walker, selected: Boolean, w: Dp, h: Dp, onClick: () -> Unit) {
    val role = Role.fromName(character.role)
    // Фаза шага: ноги и руки качаются, пока житель идёт
    val phase by rememberInfiniteTransition(label = "walk").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing)), label = "step"
    )
    val spriteH = FIGURE * spriteHeightScale(role)
    val spriteW = spriteH * 0.62f
    val total = spriteH + 34.dp // место над головой: пузырь и имя выбранного
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier
            .offset(x = w * walker.x.value - 40.dp, y = h * walker.y.value - total)
            .size(width = 80.dp, height = total)
            .alpha(walker.alpha.value)
            .testTag("resident_${character.id}")
    ) {
        // Пузырь: действие или предупреждение
        val bubble = walker.bubble ?: if (character.urgentWarning != null) "❗" else null
        if (bubble != null) {
            Text(
                text = bubble,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.9f))
                    .padding(horizontal = 3.dp)
            )
        }
        // Имя — только у выбранного
        if (selected) {
            Text(
                text = character.name,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold,
                color = DeepBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SimpsonsYellow)
                    .padding(horizontal = 4.dp)
            )
        }
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(width = spriteW + 16.dp, height = spriteH)
                .clickable(onClick = onClick)
        ) {
            // Подсветка выбранного — светящееся пятно под ногами
            if (selected) {
                Box(
                    Modifier
                        .size(width = spriteW + 12.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(SimpsonsYellow.copy(alpha = 0.8f))
                )
            }
            PersonSprite(
                role = role,
                mood = character.mood,
                walking = walker.moving,
                phase = phase,
                facingLeft = walker.facingLeft,
                modifier = Modifier.size(width = spriteW, height = spriteH)
            )
        }
    }
}

// --- Рисунок дома ---

private fun DrawScope.drawHouse() {
    val W = size.width
    val H = size.height
    fun r(x1: Float, y1: Float, x2: Float, y2: Float, color: Color) =
        drawRect(color, Offset(W * x1, H * y1), Size(W * (x2 - x1), H * (y2 - y1)))

    // Небо и трава
    drawRect(Brush.verticalGradient(listOf(Sky, SkyLow)), size = size)
    drawCircle(Color(0xFFFFF59D), radius = H * 0.06f, center = Offset(W * 0.08f, H * 0.09f))
    r(0f, HouseMap.GROUND_FLOOR, 1f, 1f, Grass)

    // Крыша и труба
    r(0.76f, 0.03f, 0.82f, 0.15f, RoofDark)
    val roof = Path().apply {
        moveTo(W * 0.0f, H * 0.2f)
        lineTo(W * 0.5f, H * 0.015f)
        lineTo(W * 1.0f, H * 0.2f)
        close()
    }
    drawPath(roof, Roof)
    drawPath(roof, RoofDark, style = Stroke(width = 3f))
    drawCircle(Window, radius = H * 0.035f, center = Offset(W * 0.5f, H * 0.12f))

    // Стены и комнаты
    r(0.03f, 0.2f, 0.97f, HouseMap.GROUND_FLOOR, Wall)
    r(0.04f, 0.2f, 0.33f, HouseMap.UPPER_FLOOR, Bath)
    r(0.335f, 0.2f, 0.655f, HouseMap.UPPER_FLOOR, Bedroom)
    r(0.66f, 0.2f, 0.96f, HouseMap.UPPER_FLOOR, KidsRoom)
    r(0.04f, HouseMap.UPPER_FLOOR + 0.02f, 0.37f, HouseMap.GROUND_FLOOR, Kitchen)
    r(0.375f, HouseMap.UPPER_FLOOR + 0.02f, 0.76f, HouseMap.GROUND_FLOOR, Living)
    r(0.765f, HouseMap.UPPER_FLOOR + 0.02f, 0.96f, HouseMap.GROUND_FLOOR, Hall)

    // Окна
    listOf(0.15f, 0.42f, 0.56f, 0.74f).forEach { x ->
        r(x, 0.27f, x + 0.07f, 0.38f, Window)
        drawRect(Color.White, Offset(W * x, H * 0.27f), Size(W * 0.07f, H * 0.11f), style = Stroke(width = 3f))
    }
    listOf(0.27f, 0.52f).forEach { x ->
        r(x, 0.63f, x + 0.08f, 0.75f, Window)
        drawRect(Color.White, Offset(W * x, H * 0.63f), Size(W * 0.08f, H * 0.12f), style = Stroke(width = 3f))
    }

    // Перекрытие между этажами, пол и наружные стены
    r(0.03f, HouseMap.UPPER_FLOOR, 0.97f, HouseMap.UPPER_FLOOR + 0.02f, FloorWood)
    r(0.03f, HouseMap.GROUND_FLOOR - 0.012f, 0.97f, HouseMap.GROUND_FLOOR, FloorWood)
    r(0.03f, 0.2f, 0.04f, HouseMap.GROUND_FLOOR, FloorWood)
    r(0.96f, 0.2f, 0.97f, HouseMap.GROUND_FLOOR, FloorWood)
    // Перегородки (с проёмами внизу — жители проходят)
    r(0.33f, 0.2f, 0.335f, 0.42f, FloorWood)
    r(0.655f, 0.2f, 0.66f, 0.42f, FloorWood)
    r(0.37f, HouseMap.UPPER_FLOOR + 0.02f, 0.375f, 0.8f, FloorWood)

    // Лестница: ступеньки от первого этажа ко второму
    val steps = 8
    for (i in 0 until steps) {
        val t = i.toFloat() / steps
        val x = HouseMap.STAIRS_BOTTOM_X + (HouseMap.STAIRS_TOP_X - HouseMap.STAIRS_BOTTOM_X) * t
        val y = HouseMap.GROUND_FLOOR - (HouseMap.GROUND_FLOOR - HouseMap.UPPER_FLOOR) * (t + 1f / steps)
        r(x, y, HouseMap.STAIRS_TOP_X + 0.015f, y + 0.012f, FloorWood)
    }
    // Дверь
    r(0.945f, 0.74f, 0.97f, HouseMap.GROUND_FLOOR - 0.012f, Door)
    drawCircle(SimpsonsYellow, radius = 3f, center = Offset(W * 0.95f, H * 0.83f))
}
