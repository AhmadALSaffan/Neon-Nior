package com.neonnoir.util

import android.text.InputType
import android.widget.EditText
import android.widget.ImageButton
import com.neonnoir.R

// Shows or hides the password in these fields each time the eye button is tapped, keeping the cursor at the end
fun ImageButton.bindPasswordToggle(vararg fields: EditText) {
    var visible = false
    setOnClickListener {
        visible = !visible
        val type = InputType.TYPE_CLASS_TEXT or
            if (visible) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
        fields.forEach { field ->
            val typeface = field.typeface
            field.inputType = type
            field.typeface = typeface
            field.setSelection(field.text?.length ?: 0)
        }
        contentDescription = if (visible) "Hide password" else "Show password"
        imageAlpha = if (visible) 255 else 150
        setColorFilter(context.getColor(if (visible) R.color.primary else R.color.on_surface_variant))
    }
    imageAlpha = 150
}
