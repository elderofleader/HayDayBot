package com.haydaybot.tasks

import com.haydaybot.service.InputController
import com.haydaybot.service.VisionEngine
import com.haydaybot.utils.BotConfig
import kotlinx.coroutines.delay

class AnimalTask(
    input: InputController,
    vision: VisionEngine,
    config: BotConfig,
) : BaseTask(input, vision, config) {

    override val displayName = "Vật nuôi"
    override val cycleMs     = config.animalCycleMs

    override suspend fun run() {
        log("── Bắt đầu lượt vật nuôi ──")
        try {
            collectAll()
            feedAll()
        } catch (e: Exception) {
            err("Lỗi tác vụ vật nuôi.", e)
        } finally {
            markDone()
            log("── Hoàn tất lượt vật nuôi ──")
        }
    }

    private suspend fun collectAll() {
        var collected = 0
        repeat(20) {
            val bmp = screen() ?: return
            val match = vision.find(bmp, "animals", "collect_ready") ?: return
            tapMatch(match)
            collected++
            delay(400)
            screen()?.let { s ->
                vision.find(s, "animals", "collect_btn")?.let { tapMatch(it) }
            }
        }
        log("Đã thu sản phẩm từ $collected vật nuôi.")
    }

    private suspend fun feedAll() {
        var fed = 0
        repeat(20) {
            val bmp = screen() ?: return
            if (vision.find(bmp, "animals", "silo_empty") != null) {
                warn("Kho thức ăn trống — không thể cho ăn.")
                return
            }
            val match = vision.find(bmp, "animals", "feed_bubble") ?: return
            tapMatch(match)
            delay(400)
            var btn: VisionEngine.MatchResult? = null
            repeat(6) {
                if (btn == null) {
                    btn = screen()?.let { s -> vision.find(s, "animals", "feed_btn") }
                    if (btn == null) delay(500)
                }
            }
            if (btn != null) {
                tapMatch(btn)
                fed++
            }
            delay(300)
        }
        log("Đã cho ăn $fed vật nuôi.")
    }
}
