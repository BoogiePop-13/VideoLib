package com.local.videolib.ui.settings

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.RecyclerView

/** Preserve native switch motion while keeping the requested quiet click feedback. */
internal fun PreferenceFragmentCompat.disableSwitchClickRipples() {
    val recycler = listView
    val listener = object : RecyclerView.OnChildAttachStateChangeListener {
        override fun onChildViewAttachedToWindow(view: View) { view.clearSwitchRipples() }
        override fun onChildViewDetachedFromWindow(view: View) = Unit
    }
    recycler.addOnChildAttachStateChangeListener(listener)
    view?.clearSwitchRipples()
    viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            recycler.removeOnChildAttachStateChangeListener(listener)
        }
    })
}

private fun View.clearSwitchRipples(): Boolean {
    var containsSwitch = this is SwitchCompat
    if (this is ViewGroup) {
        for (index in 0 until childCount) {
            if (getChildAt(index).clearSwitchRipples()) containsSwitch = true
        }
    }
    if (containsSwitch) (background?.mutate() as? RippleDrawable)?.setColor(ColorStateList.valueOf(Color.TRANSPARENT))
    return containsSwitch
}
