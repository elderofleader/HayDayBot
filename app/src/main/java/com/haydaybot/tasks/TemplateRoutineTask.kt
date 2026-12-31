package com.haydaybot.tasks

import com.haydaybot.service.InputController
import com.haydaybot.service.VisionEngine
import com.haydaybot.utils.BotConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class TemplateRoutineTask(
    input: InputController,
    vision: VisionEngine,
    config: BotConfig,
    override val displayName: String,
    private val category: String,
    private val steps: List<String>,
) : BaseTask(input, vision, config) {

    override val cycleMs = config.featureCycleMs

    override suspend fun run() {
        try {
            if (steps.isEmpty()) {
                warn("Chưa cấu hình chuỗi mẫu cho tác vụ này; bỏ qua.")
                return
            }

            for (template in steps) {
                val frame = screen() ?: return
                val match = vision.find(frame, category, template)
                if (match == null) {
                    log("Không thấy mẫu '$template'; dừng chuỗi để tránh thao tác ngoài dự kiến.")
                    return
                }
                tapMatch(match)
                delay(config.featureStepDelayMs)
            }
            log("Đã hoàn thành chuỗi mẫu.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            err("Lỗi khi chạy chuỗi mẫu.", e)
        } finally {
            markDone()
        }
    }
}
