package com.chatworld.app.utils

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions

fun View.visible() { visibility = View.VISIBLE }
fun View.invisible() { visibility = View.INVISIBLE }
fun View.gone() { visibility = View.GONE }
fun View.visibleIf(condition: Boolean) { visibility = if (condition) View.VISIBLE else View.GONE }

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
fun Fragment.toast(msg: String) = requireContext().toast(msg)

fun Context.copyToClipboard(label: String, text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    toast("Copied to clipboard")
}

fun Context.openUrl(url: String) {
    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: Exception) { toast("Cannot open link") }
}

fun Context.dialNumber(phone: String) {
    try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
    catch (_: Exception) { toast("Cannot make call") }
}

fun Context.sendEmail(email: String) {
    try { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))) }
    catch (_: Exception) { toast("No email app found") }
}

fun ImageView.loadCircle(url: String?, placeholder: Int = com.chatworld.app.R.drawable.ic_person) {
    Glide.with(context)
        .load(url?.ifBlank { null })
        .placeholder(placeholder)
        .error(placeholder)
        .circleCrop()
        .transition(DrawableTransitionOptions.withCrossFade())
        .into(this)
}

fun ImageView.loadRounded(url: String?, radius: Int = 12) {
    Glide.with(context)
        .load(url?.ifBlank { null })
        .transition(DrawableTransitionOptions.withCrossFade())
        .into(this)
}

fun Activity.hideKeyboard() {
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
}

fun View.showKeyboard() {
    requestFocus()
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
}

fun String.formatPhoneNumber(): String {
    val digits = filter { it.isDigit() || it == '+' }
    return if (digits.length >= 10) digits else this
}

fun Long.toFormattedSize(): String {
    val kb = this / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.1f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else      -> "$this B"
    }
}
