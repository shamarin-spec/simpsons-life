package ru.college.simpsonslife.ui.house

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.college.simpsonslife.data.model.SimAction
import kotlin.math.abs
import kotlin.random.Random

// Схема дома в долях ширины/высоты: два этажа, лестница справа, дверь на первом этаже.
// Координаты жителя — точка, где стоят его ноги.
object HouseMap {
    const val UPPER_FLOOR = 0.555f
    const val GROUND_FLOOR = 0.92f
    const val STAIRS_BOTTOM_X = 0.79f
    const val STAIRS_TOP_X = 0.94f
    const val DOOR_X = 0.955f
}

enum class Floor(val y: Float) { UPPER(HouseMap.UPPER_FLOOR), GROUND(HouseMap.GROUND_FLOOR) }

// Место в доме, куда житель идёт заниматься делом
enum class Spot(val x: Float, val floor: Floor) {
    STOVE(0.08f, Floor.GROUND),
    TABLE(0.23f, Floor.GROUND),
    COUCH(0.47f, Floor.GROUND),
    LIVING(0.60f, Floor.GROUND),
    PHONE(0.72f, Floor.GROUND),
    DOOR(HouseMap.DOOR_X, Floor.GROUND),
    BATH(0.09f, Floor.UPPER),
    MIRROR(0.24f, Floor.UPPER),
    PARENTS_BED(0.47f, Floor.UPPER),
    TOYS(0.69f, Floor.UPPER),
    KIDS_BED(0.78f, Floor.UPPER),
    DESK(0.88f, Floor.UPPER);

    companion object {
        // Куда идти ради действия; «уходящие» действия (работа, школа, улица) ведут к двери
        fun forAction(action: SimAction, age: Int): Spot = when (action) {
            SimAction.EAT -> TABLE
            SimAction.COOK -> STOVE
            SimAction.SLEEP -> if (age < 18) KIDS_BED else PARENTS_BED
            SimAction.TV, SimAction.BOOK, SimAction.STORY -> COUCH
            SimAction.SHOWER -> BATH
            SimAction.HAIR -> MIRROR
            SimAction.PLAY, SimAction.PACIFIER -> TOYS
            SimAction.CLEAN -> LIVING
            SimAction.PRANK -> PHONE
            SimAction.HOMEWORK, SimAction.SAX -> DESK
            SimAction.WORK, SimAction.SCHOOL, SimAction.BOWLING, SimAction.SKATE, SimAction.LEMONADE -> DOOR
        }

        fun leavesHouse(action: SimAction) = forAction(action, 30) == DOOR

        val wanderSpots = entries.filter { it != DOOR }
    }
}

// Житель на сцене: положение, «пузырь» над головой, ушёл ли из дома
@Stable
class Walker(startX: Float, startFloor: Floor) {
    val x = Animatable(startX)
    val y = Animatable(startFloor.y)
    var floor by mutableStateOf(startFloor)
    var moving by mutableStateOf(false)
    var facingLeft by mutableStateOf(false)
    var busy by mutableStateOf(false)      // идёт выполнять действие — гулять не отвлекается
    var bubble by mutableStateOf<String?>(null)
    val alpha = Animatable(1f)
    var job: Job? = null
}

// Сцена дома: жители бродят сами, а по команде идут к нужному месту.
// Это только картинка — правила и результат действия по-прежнему решает сервер.
@Stable
class HouseScene(private val scope: CoroutineScope) {
    val walkers = mutableStateMapOf<Long, Walker>()
    private val random = Random(System.nanoTime())

    // Синхронизировать набор жителей с состоянием игры
    fun sync(ids: List<Long>) {
        walkers.keys.filter { it !in ids }.forEach { walkers.remove(it)?.job?.cancel() }
        ids.forEach { id ->
            if (id !in walkers) {
                val spot = Spot.wanderSpots.random(random)
                val walker = Walker(clampX(spot.x + jitter(id)), spot.floor)
                walkers[id] = walker
                walker.job = scope.launch { wander(walker, id) }
            }
        }
    }

    // Отправить жителя делать дело: дойти, выполнить (запрос к серверу), показать итог, вернуться к прогулкам
    fun perform(id: Long, action: SimAction, age: Int, onArrive: suspend () -> Boolean, onLeftHouse: (() -> Unit)? = null) {
        val walker = walkers[id] ?: return
        if (walker.busy) return
        walker.job?.cancel()
        walker.busy = true
        walker.job = scope.launch {
            try {
                walker.bubble = "💭"
                walkTo(walker, Spot.forAction(action, age), id)
                walker.bubble = null
                if (onLeftHouse != null) {
                    // Смена на АЭС: дошёл до двери — дальше миниигра на отдельном экране
                    walker.busy = false
                    onLeftHouse()
                    return@launch
                }
                val ok = onArrive()
                if (ok && Spot.leavesHouse(action)) {
                    walker.alpha.animateTo(0f, tween(400))
                    delay(1_800)
                    walker.bubble = action.emoji
                    walker.alpha.animateTo(1f, tween(400))
                    delay(1_500)
                } else {
                    walker.bubble = if (ok) action.emoji else "❌"
                    delay(2_500)
                }
            } finally {
                walker.bubble = null
                walker.busy = false
                walker.alpha.snapTo(1f)
            }
            wander(walker, id)
        }
    }

    private suspend fun wander(walker: Walker, id: Long) {
        while (true) {
            delay(2_500L + random.nextLong(5_000))
            walkTo(walker, Spot.wanderSpots.random(random), id)
        }
    }

    private suspend fun walkTo(walker: Walker, spot: Spot, id: Long) {
        val targetX = clampX(spot.x + jitter(id))
        walker.moving = true
        try {
            if (walker.floor != spot.floor) {
                // Через лестницу: на первом этаже она начинается слева, на втором заканчивается справа
                val (fromX, toX) = if (walker.floor == Floor.GROUND) HouseMap.STAIRS_BOTTOM_X to HouseMap.STAIRS_TOP_X
                else HouseMap.STAIRS_TOP_X to HouseMap.STAIRS_BOTTOM_X
                move(walker, fromX)
                walker.facingLeft = toX < fromX
                val climb = tween<Float>(900, easing = LinearEasing)
                coroutineScope {
                    launch { walker.x.animateTo(toX, climb) }
                    walker.y.animateTo(spot.floor.y, climb)
                }
                walker.floor = spot.floor
            }
            move(walker, targetX)
        } finally {
            walker.moving = false
        }
    }

    private suspend fun move(walker: Walker, to: Float) {
        val x = walker.x
        if (abs(x.value - to) > 0.005f) walker.facingLeft = to < x.value
        val ms = (abs(x.value - to) * WALK_MS_PER_HOUSE).toInt().coerceAtLeast(120)
        x.animateTo(to, tween(ms, easing = LinearEasing))
    }

    // Жители не стоят ровно друг на друге
    private fun jitter(id: Long): Float = ((id % 5) - 2) * 0.03f

    // Не заходить в стены дома
    private fun clampX(x: Float) = x.coerceIn(0.08f, 0.935f)

    companion object {
        private const val WALK_MS_PER_HOUSE = 2_600f
    }
}
