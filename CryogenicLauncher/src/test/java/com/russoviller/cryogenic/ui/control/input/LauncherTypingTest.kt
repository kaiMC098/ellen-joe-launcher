package com.russoviller.cryogenic.ui.control.input

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import com.russoviller.cryogenic.ui.preview.ShadowMMKV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Os campos do Launcher também não repetem a palavra quando a ligação com o teclado recomeça. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class LauncherTypingTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun compose(v: View): View? = if (v.javaClass.simpleName == "AndroidComposeView") v else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { compose(g.getChildAt(it)) } }

    @Test
    fun aWordIsNotRepeated() {
        var text by mutableStateOf("")
        rule.setContent { GuardedTyping { BasicTextField(text, { text = it }, Modifier.testTag("campo")) } }
        rule.onNodeWithTag("campo").requestFocus(); rule.waitForIdle()
        val view = compose(rule.activity.window.decorView)!!
        fun link(): InputConnection { var c: InputConnection? = null; rule.runOnUiThread { c = view.onCreateInputConnection(EditorInfo()) }; assertNotNull(c); return c!! }
        fun type(what: () -> Unit) { rule.runOnUiThread(what); rule.waitForIdle() }
        var c = link(); for (i in 1..6) type { c.setComposingText("Ultimo".substring(0, i), 1) }
        type { c.commitText("Último", 1) }; type { c.commitText(" ", 1) }; assertEquals("Último ", text)
        c = link(); type { c.setComposingText("Último e", 1) }; assertEquals("Último e", text)
        type { c.setComposingText("Último es", 1) }; type { c.commitText("Último esse", 1) }; assertEquals("Último esse", text)
        //a mesma palavra duas vezes, de propósito
        type { c.commitText(" ", 1) }; type { c.setComposingText("esse", 1) }; assertEquals("Último esse esse", text)
    }
}
