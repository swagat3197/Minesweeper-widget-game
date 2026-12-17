package com.example.minesweeperwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.widget.RemoteViews
import kotlin.random.Random

class MinesweeperWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val state = loadState(context, appWidgetId)
            saveState(context, appWidgetId, state)
            renderWidget(context, appWidgetManager, appWidgetId, state)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_CELL_CLICK && action != ACTION_TOGGLE_MODE && action != ACTION_RESET) {
            return
        }

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val state = loadState(context, appWidgetId)
        when (action) {
            ACTION_RESET -> {
                state.reset()
            }
            ACTION_TOGGLE_MODE -> {
                if (state.status == STATUS_READY || state.status == STATUS_PLAYING) {
                    state.flagMode = !state.flagMode
                }
            }
            ACTION_CELL_CLICK -> {
                val cellIndex = intent.getIntExtra(EXTRA_CELL_INDEX, -1)
                if (cellIndex in 0 until TOTAL_CELLS) {
                    handleCellTap(state, cellIndex)
                }
            }
        }

        saveState(context, appWidgetId, state)
        val manager = AppWidgetManager.getInstance(context)
        renderWidget(context, manager, appWidgetId, state)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            prefs.remove("mines_$id")
            prefs.remove("revealed_$id")
            prefs.remove("flagged_$id")
            prefs.remove("init_$id")
            prefs.remove("status_$id")
            prefs.remove("flag_mode_$id")
            prefs.remove("hit_idx_$id")
        }
        prefs.apply()
    }

    private fun handleCellTap(state: GameState, index: Int) {
        if (state.status == STATUS_WON || state.status == STATUS_LOST) return

        if (state.flagMode) {
            if (!state.revealed[index]) {
                state.flagged[index] = !state.flagged[index]
            }
            return
        }

        // Chording: tapping an already revealed number reveals unflagged neighbors
        // when the count of adjacent flags equals the tile's number.
        if (state.revealed[index]) {
            val count = adjacentMines(state, index)
            if (count > 0 && adjacentFlags(state, index) == count) {
                for (n in neighbors(index)) {
                    if (!state.revealed[n] && !state.flagged[n]) {
                        digCell(state, n)
                        if (state.status == STATUS_LOST || state.status == STATUS_WON) break
                    }
                }
            }
            return
        }

        if (state.flagged[index]) return

        if (!state.initialized) {
            placeMines(state, safeIndex = index)
            state.initialized = true
            state.status = STATUS_PLAYING
        }

        digCell(state, index)
    }

    private fun digCell(state: GameState, startIndex: Int) {
        if (state.mines[startIndex]) {
            state.status = STATUS_LOST
            state.hitIndex = startIndex
            for (i in 0 until TOTAL_CELLS) {
                if (state.mines[i]) state.revealed[i] = true
            }
            return
        }

        // Iterative flood-fill BFS
        val queue = ArrayDeque<Int>()
        queue.add(startIndex)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (state.revealed[cur] || state.flagged[cur] || state.mines[cur]) continue
            state.revealed[cur] = true
            if (adjacentMines(state, cur) == 0) {
                for (n in neighbors(cur)) {
                    if (!state.revealed[n] && !state.flagged[n]) {
                        queue.add(n)
                    }
                }
            }
        }

        // Win check: all non-mine cells revealed
        var revealedCount = 0
        for (i in 0 until TOTAL_CELLS) {
            if (state.revealed[i] && !state.mines[i]) revealedCount++
        }
        if (revealedCount == TOTAL_CELLS - MINE_COUNT) {
            state.status = STATUS_WON
            for (i in 0 until TOTAL_CELLS) {
                if (state.mines[i]) state.flagged[i] = true
            }
        }
    }

    private fun placeMines(state: GameState, safeIndex: Int) {
        state.mines.fill(false)
        val candidates = (0 until TOTAL_CELLS).filter { it != safeIndex }.toMutableList()
        candidates.shuffle(Random(System.nanoTime()))
        for (i in 0 until MINE_COUNT) {
            state.mines[candidates[i]] = true
        }
    }

    private fun neighbors(index: Int): List<Int> {
        val row = index / GRID_SIZE
        val col = index % GRID_SIZE
        val list = ArrayList<Int>(8)
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = row + dr
                val nc = col + dc
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
                    list.add(nr * GRID_SIZE + nc)
                }
            }
        }
        return list
    }

    private fun adjacentMines(state: GameState, index: Int): Int {
        var count = 0
        for (n in neighbors(index)) {
            if (state.mines[n]) count++
        }
        return count
    }

    private fun adjacentFlags(state: GameState, index: Int): Int {
        var count = 0
        for (n in neighbors(index)) {
            if (state.flagged[n]) count++
        }
        return count
    }

    private fun renderWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        state: GameState
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_minesweeper)

        // Header: mine counter
        val flagsUsed = state.flagged.count { it }
        val minesLeft = MINE_COUNT - flagsUsed
        views.setTextViewText(R.id.tv_mines_left, "💣 $minesLeft")

        // Header: status
        when (state.status) {
            STATUS_READY -> {
                views.setTextViewText(R.id.tv_status, "READY")
                views.setTextColor(R.id.tv_status, COLOR_STATUS_MUTED)
            }
            STATUS_PLAYING -> {
                views.setTextViewText(R.id.tv_status, "PLAY")
                views.setTextColor(R.id.tv_status, COLOR_STATUS_PLAY)
            }
            STATUS_WON -> {
                views.setTextViewText(R.id.tv_status, "WIN!")
                views.setTextColor(R.id.tv_status, COLOR_STATUS_WIN)
            }
            STATUS_LOST -> {
                views.setTextViewText(R.id.tv_status, "BOOM")
                views.setTextColor(R.id.tv_status, COLOR_STATUS_LOSE)
            }
        }

        // Header: mode button
        if (state.flagMode) {
            views.setTextViewText(R.id.btn_mode, "🚩 FLAG")
            views.setInt(R.id.btn_mode, "setBackgroundResource", R.drawable.btn_mode_flag)
        } else {
            views.setTextViewText(R.id.btn_mode, "⛏ DIG")
            views.setInt(R.id.btn_mode, "setBackgroundResource", R.drawable.btn_mode_dig)
        }
        views.setOnClickPendingIntent(
            R.id.btn_mode,
            buildPendingIntent(context, appWidgetId, ACTION_TOGGLE_MODE, -1)
        )

        // Header: reset button
        views.setOnClickPendingIntent(
            R.id.btn_reset,
            buildPendingIntent(context, appWidgetId, ACTION_RESET, -1)
        )

        // Render all 36 grid cells
        for (i in 0 until TOTAL_CELLS) {
            val viewId = CELL_IDS[i]
            when {
                state.status == STATUS_LOST && state.mines[i] -> {
                    val bg = if (i == state.hitIndex) R.drawable.cell_mine_hit else R.drawable.cell_mine
                    views.setInt(viewId, "setBackgroundResource", bg)
                    views.setTextViewText(viewId, "💣")
                    views.setTextColor(viewId, Color.WHITE)
                }
                state.status == STATUS_LOST && state.flagged[i] && !state.mines[i] -> {
                    views.setInt(viewId, "setBackgroundResource", R.drawable.cell_mine)
                    views.setTextViewText(viewId, "✕")
                    views.setTextColor(viewId, Color.parseColor("#FCA5A5"))
                }
                state.revealed[i] -> {
                    views.setInt(viewId, "setBackgroundResource", R.drawable.cell_revealed)
                    val adj = adjacentMines(state, i)
                    if (adj > 0) {
                        views.setTextViewText(viewId, adj.toString())
                        views.setTextColor(viewId, NUMBER_COLORS[adj])
                    } else {
                        views.setTextViewText(viewId, "")
                    }
                }
                state.flagged[i] -> {
                    views.setInt(viewId, "setBackgroundResource", R.drawable.cell_flag)
                    views.setTextViewText(viewId, "🚩")
                    views.setTextColor(viewId, Color.parseColor("#FDE68A"))
                }
                else -> {
                    views.setInt(viewId, "setBackgroundResource", R.drawable.cell_hidden)
                    views.setTextViewText(viewId, "")
                }
            }

            views.setOnClickPendingIntent(
                viewId,
                buildPendingIntent(context, appWidgetId, ACTION_CELL_CLICK, i)
            )
        }

        manager.updateAppWidget(appWidgetId, views)
    }

    private fun buildPendingIntent(
        context: Context,
        appWidgetId: Int,
        action: String,
        cellIndex: Int
    ): PendingIntent {
        val intent = Intent(context, MinesweeperWidget::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            if (cellIndex >= 0) putExtra(EXTRA_CELL_INDEX, cellIndex)
            data = Uri.parse("minesweeper://widget/$appWidgetId/$action/$cellIndex")
        }
        val codeOffset = when (action) {
            ACTION_CELL_CLICK -> cellIndex + 1
            ACTION_TOGGLE_MODE -> 90
            ACTION_RESET -> 91
            else -> 99
        }
        val requestCode = (appWidgetId * 100) + codeOffset
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun loadState(context: Context, appWidgetId: Int): GameState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mines = decodeBits(prefs.getString("mines_$appWidgetId", null))
        val revealed = decodeBits(prefs.getString("revealed_$appWidgetId", null))
        val flagged = decodeBits(prefs.getString("flagged_$appWidgetId", null))
        val init = prefs.getBoolean("init_$appWidgetId", false)
        val status = prefs.getInt("status_$appWidgetId", STATUS_READY)
        val flagMode = prefs.getBoolean("flag_mode_$appWidgetId", false)
        val hitIdx = prefs.getInt("hit_idx_$appWidgetId", -1)
        return GameState(mines, revealed, flagged, init, status, flagMode, hitIdx)
    }

    private fun saveState(context: Context, appWidgetId: Int, state: GameState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("mines_$appWidgetId", encodeBits(state.mines))
            .putString("revealed_$appWidgetId", encodeBits(state.revealed))
            .putString("flagged_$appWidgetId", encodeBits(state.flagged))
            .putBoolean("init_$appWidgetId", state.initialized)
            .putInt("status_$appWidgetId", state.status)
            .putBoolean("flag_mode_$appWidgetId", state.flagMode)
            .putInt("hit_idx_$appWidgetId", state.hitIndex)
            .apply()
    }

    private fun encodeBits(arr: BooleanArray): String =
        buildString(arr.size) { for (b in arr) append(if (b) '1' else '0') }

    private fun decodeBits(raw: String?): BooleanArray {
        val arr = BooleanArray(TOTAL_CELLS)
        if (raw != null && raw.length == TOTAL_CELLS) {
            for (i in 0 until TOTAL_CELLS) {
                arr[i] = raw[i] == '1'
            }
        }
        return arr
    }

    private class GameState(
        val mines: BooleanArray = BooleanArray(TOTAL_CELLS),
        val revealed: BooleanArray = BooleanArray(TOTAL_CELLS),
        val flagged: BooleanArray = BooleanArray(TOTAL_CELLS),
        var initialized: Boolean = false,
        var status: Int = STATUS_READY,
        var flagMode: Boolean = false,
        var hitIndex: Int = -1
    ) {
        fun reset() {
            mines.fill(false)
            revealed.fill(false)
            flagged.fill(false)
            initialized = false
            status = STATUS_READY
            flagMode = false
            hitIndex = -1
        }
    }

    companion object {
        private const val GRID_SIZE = 6
        private const val TOTAL_CELLS = GRID_SIZE * GRID_SIZE
        private const val MINE_COUNT = 6

        private const val STATUS_READY = 0
        private const val STATUS_PLAYING = 1
        private const val STATUS_WON = 2
        private const val STATUS_LOST = 3

        private const val PREFS_NAME = "minesweeper_widget_prefs"
        private const val ACTION_CELL_CLICK = "com.example.minesweeperwidget.CELL_CLICK"
        private const val ACTION_TOGGLE_MODE = "com.example.minesweeperwidget.TOGGLE_MODE"
        private const val ACTION_RESET = "com.example.minesweeperwidget.RESET"
        private const val EXTRA_CELL_INDEX = "cell_index"

        private val COLOR_STATUS_MUTED = Color.parseColor("#94A3B8")
        private val COLOR_STATUS_PLAY = Color.parseColor("#38BDF8")
        private val COLOR_STATUS_WIN = Color.parseColor("#4ADE80")
        private val COLOR_STATUS_LOSE = Color.parseColor("#F87171")

        private val NUMBER_COLORS = intArrayOf(
            Color.TRANSPARENT,
            Color.parseColor("#60A5FA"), // 1 - blue
            Color.parseColor("#4ADE80"), // 2 - green
            Color.parseColor("#F87171"), // 3 - red
            Color.parseColor("#A78BFA"), // 4 - violet
            Color.parseColor("#FB923C"), // 5 - orange
            Color.parseColor("#2DD4BF"), // 6 - teal
            Color.parseColor("#F472B6"), // 7 - pink
            Color.parseColor("#E5E7EB")  // 8 - light grey
        )

        private val CELL_IDS = intArrayOf(
            R.id.cell_0,
            R.id.cell_1,
            R.id.cell_2,
            R.id.cell_3,
            R.id.cell_4,
            R.id.cell_5,
            R.id.cell_6,
            R.id.cell_7,
            R.id.cell_8,
            R.id.cell_9,
            R.id.cell_10,
            R.id.cell_11,
            R.id.cell_12,
            R.id.cell_13,
            R.id.cell_14,
            R.id.cell_15,
            R.id.cell_16,
            R.id.cell_17,
            R.id.cell_18,
            R.id.cell_19,
            R.id.cell_20,
            R.id.cell_21,
            R.id.cell_22,
            R.id.cell_23,
            R.id.cell_24,
            R.id.cell_25,
            R.id.cell_26,
            R.id.cell_27,
            R.id.cell_28,
            R.id.cell_29,
            R.id.cell_30,
            R.id.cell_31,
            R.id.cell_32,
            R.id.cell_33,
            R.id.cell_34,
            R.id.cell_35
        )
    }
}
