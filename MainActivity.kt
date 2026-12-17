package com.example.minesweeperwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Button
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btn_pin_widget).setOnClickListener {
            val manager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, MinesweeperWidget::class.java)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(
                    this,
                    "Long-press your home screen → Widgets → Minesweeper Widget",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
