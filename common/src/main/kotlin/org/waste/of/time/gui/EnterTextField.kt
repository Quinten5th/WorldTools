package org.waste.of.time.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import org.waste.of.time.manager.CaptureManager
import net.minecraft.client.input.KeyEvent

class EnterTextField(
    textRenderer: Font, x: Int, y: Int, width: Int, height: Int, message: Component, val client: Minecraft?
) : EditBox(textRenderer, x, y, width, height, message) {
    override fun keyPressed(keyInput: KeyEvent): Boolean {
        if (keyInput.isConfirmation) {
            if (CaptureManager.capturing) {
                client?.gui?.setScreen(null)
                CaptureManager.stop()
            } else {
                client?.gui?.setScreen(null)
                CaptureManager.start(value)
            }
            return true
        }
        return super.keyPressed(keyInput)
    }
}