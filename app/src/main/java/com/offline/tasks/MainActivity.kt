package com.offline.tasks

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private data class TaskItem(
        val id: Long,
        val text: String,
        var done: Boolean
    )

    private val tasks = mutableListOf<TaskItem>()
    private lateinit var tasksContainer: LinearLayout
    private lateinit var counterLabel: TextView
    private lateinit var statusHint: TextView

    private val channelId = "tasks_badge_channel"
    private val notificationId = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()
        requestNotifPermissionIfNeeded()
        loadTasks()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121418"))
            setPadding(44, 56, 44, 44)
        }

        // Верхняя панель с заголовком и счётчиком
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "МОИ ЗАДАЧИ"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        counterLabel = TextView(this).apply {
            text = "0"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(28, 10, 28, 10)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = 32f
            }
        }

        headerRow.addView(title)
        headerRow.addView(counterLabel)
        root.addView(headerRow)

        statusHint = TextView(this).apply {
            text = "Активные задачи отображаются на значке приложения"
            textSize = 12f
            setTextColor(Color.parseColor("#9CA3AF"))
            setPadding(0, 8, 0, 28)
        }
        root.addView(statusHint)

        // Поле ввода новой задачи и кнопка добавления
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 24)
        }

        val inputField = EditText(this).apply {
            hint = "Новая задача..."
            setHintTextColor(Color.parseColor("#6B7280"))
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(32, 26, 32, 26)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E222A"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = 16
            }
        }

        val addButton = Button(this).apply {
            text = "+"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#059669"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(130, LinearLayout.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                val raw = inputField.text.toString().trim()
                if (raw.isNotEmpty()) {
                    tasks.add(0, TaskItem(System.currentTimeMillis(), raw, false))
                    inputField.setText("")
                    saveAndRefresh()
                }
            }
        }

        inputRow.addView(inputField)
        inputRow.addView(addButton)
        root.addView(inputRow)

        // Прокручиваемый список задач
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        tasksContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(tasksContainer)
        root.addView(scroll)

        // Кнопка очистки выполненных
        val clearDoneBtn = Button(this).apply {
            text = "Удалить выполненные"
            textSize = 14f
            setTextColor(Color.parseColor("#E5E7EB"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1F2937"))
                cornerRadius = 20f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
            setOnClickListener {
                val removed = tasks.removeAll { it.done }
                if (removed) {
                    saveAndRefresh()
                } else {
                    Toast.makeText(this@MainActivity, "Нет выполненных задач", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(clearDoneBtn)

        setContentView(root)
        renderTasks()
        updateAppIconBadge()
    }

    private fun renderTasks() {
        tasksContainer.removeAllViews()

        val activeCount = tasks.count { !it.done }
        counterLabel.text = activeCount.toString()

        if (tasks.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = "Список пуст. Добавьте первую задачу выше."
                textSize = 15f
                setTextColor(Color.parseColor("#6B7280"))
                gravity = Gravity.CENTER
                setPadding(0, 80, 0, 80)
            }
            tasksContainer.addView(emptyView)
            return
        }

        for (task in tasks) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(24, 22, 20, 22)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (task.done) "#161920" else "#1E222A"))
                    cornerRadius = 22f
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 14
                }
            }

            val checkBox = CheckBox(this).apply {
                isChecked = task.done
                setOnCheckedChangeListener { _, isChecked ->
                    task.done = isChecked
                    saveAndRefresh()
                }
            }

            val label = TextView(this).apply {
                text = task.text
                textSize = 16f
                setTextColor(Color.parseColor(if (task.done) "#6B7280" else "#F3F4F6"))
                if (task.done) {
                    paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                }
                setPadding(16, 0, 16, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    task.done = !task.done
                    saveAndRefresh()
                }
            }

            val delBtn = TextView(this).apply {
                text = "✕"
                textSize = 18f
                setTextColor(Color.parseColor("#F87171"))
                setPadding(20, 8, 20, 8)
                setOnClickListener {
                    tasks.removeAll { it.id == task.id }
                    saveAndRefresh()
                }
            }

            card.addView(checkBox)
            card.addView(label)
            card.addView(delBtn)
            tasksContainer.addView(card)
        }
    }

    private fun saveAndRefresh() {
        saveTasks()
        renderTasks()
        updateAppIconBadge()
    }

    private fun saveTasks() {
        val arr = JSONArray()
        for (t in tasks) {
            val obj = JSONObject()
            obj.put("id", t.id)
            obj.put("text", t.text)
            obj.put("done", t.done)
            arr.put(obj)
        }
        getSharedPreferences("tasks_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("tasks_json", arr.toString())
            .apply()
    }

    private fun loadTasks() {
        tasks.clear()
        val raw = getSharedPreferences("tasks_prefs", Context.MODE_PRIVATE)
            .getString("tasks_json", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                tasks.add(
                    TaskItem(
                        id = obj.getLong("id"),
                        text = obj.getString("text"),
                        done = obj.getBoolean("done")
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Счётчик активных задач",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Показывает количество невыполненных задач на значке приложения"
                setShowBadge(true)
                enableLights(false)
                enableVibration(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateAppIconBadge()
    }

    private fun updateAppIconBadge() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val activeCount = tasks.count { !it.done }

        if (activeCount <= 0) {
            nm.cancel(notificationId)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            statusHint.text = "Разрешите уведомления в настройках, чтобы цифра горела на иконке"
            return
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val preview = tasks.filter { !it.done }.take(3).joinToString(" • ") { it.text }

        val notification = Notification.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Активных задач: $activeCount")
            .setContentText(preview)
            .setNumber(activeCount)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()

        nm.notify(notificationId, notification)
    }
}
