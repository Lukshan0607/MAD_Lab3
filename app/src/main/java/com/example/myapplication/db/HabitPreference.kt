package com.example.myapplication.db

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager
import com.example.myapplication.model.Habit
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.toString

class HabitPreference(val context: Context) {

    private var preference: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
    private var preferenceEditor: SharedPreferences.Editor = preference.edit()

    fun getAllHabits(): List<Habit> {
        val data = preference.getString("habits", "[]")
        val currentData = JSONArray(data)
        val list: MutableList<Habit> = mutableListOf()

        for (i in 0 until currentData.length()) {
            val obj = currentData.getJSONObject(i)
            list.add(Habit(obj.getString("name"), obj.getLong("time")))
        }

        return list.sortedBy { it.time }
    }

    fun insert(name: String, timeInMillis: Long): Boolean{

        val data = preference.getString("habits","[]")
        val currentData = JSONArray(data)

        // check for duplicate time
        for (i in 0 until currentData.length()){
            val obj = currentData.getJSONObject(i)
            if(obj.optLong("time", -1L) == timeInMillis){
                return false
            }
        }

        val newObj = JSONObject()
        newObj.put("time",timeInMillis)
        newObj.put("name",name)
        currentData.put(newObj)

        preferenceEditor.putString("habits",currentData.toString())
        preferenceEditor.commit()
        return true

    }

    fun update(oldTime: Long, newName: String, newTimeInMillis: Long): Boolean{

        val data = preference.getString("habits","[]")
        val currentData = JSONArray(data)

        for (i in 0 until currentData.length()){
            val obj = currentData.getJSONObject(i)
            val t = obj.optLong("time", -1L)
            if(t == newTimeInMillis && t != oldTime){
                return false
            }
        }

        val newJsonArray = JSONArray()
        for(i in 0 until currentData.length()){
            val currentObject = currentData.getJSONObject(i)
            if(currentObject.getLong("time") == oldTime){
                val newObj = JSONObject()
                newObj.put("time", newTimeInMillis)
                newObj.put("name", newName)
                newJsonArray.put(newObj)
            }else{
                newJsonArray.put(currentObject)
            }
        }

        preferenceEditor.putString("habits",newJsonArray.toString())
        preferenceEditor.commit()
        return true

    }

    fun setCompletion(habitTime: Long, isoDate: String, completed: Boolean){
        val data = preference.getString("habit_completions","{}")
        val root = JSONObject(data)

        val key = habitTime.toString()
        val obj = if(root.has(key)) root.getJSONObject(key) else JSONObject()

        obj.put(isoDate, completed)
        root.put(key, obj)

        preferenceEditor.putString("habit_completions", root.toString())
        preferenceEditor.commit()
    }

    fun getCompletion(): Map<String, Double> {
        val data = preference.getString("habit_completions", "{}")
        val root = JSONObject(data)
        val allHabits = getAllHabits()

        // Build a set of all dates present in completions
        val allDates = mutableSetOf<String>()
        val habitKeys = root.keys()
        while (habitKeys.hasNext()) {
            val habitKey = habitKeys.next()
            val habitObj = root.getJSONObject(habitKey)
            val dates = habitObj.keys()
            while (dates.hasNext()) {
                allDates.add(dates.next())
            }
        }

        // For each date, count how many habits existed and how many were completed
        val result = mutableMapOf<String, Double>()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        for (date in allDates) {
            // Find habits that existed on this date (habit.time <= date)
            val dateObj = dateFormat.parse(date)
            val habitsOnDate = allHabits.filter { habit ->
                // habit.time is in millis, dateObj is Date
                habit.time <= (dateObj?.time ?: 0L) + 24*60*60*1000 - 1 // include the whole day
            }
            val totalHabits = habitsOnDate.size
            if (totalHabits == 0) {
                result[date] = 0.0
                continue
            }
            // Count completed
            var completed = 0
            for (habit in habitsOnDate) {
                val key = habit.time.toString()
                if (root.has(key)) {
                    val obj = root.getJSONObject(key)
                    if (obj.optBoolean(date, false)) completed++
                }
            }
            result[date] = (completed.toDouble() / totalHabits.toDouble()) * 100.0
        }
        return result.toSortedMap()
    }

    fun getTodayCompletionPercentage(): Double {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = dateFormat.format(Date())

        val allCompletion = getCompletion()
        return allCompletion[today] ?: 0.0
    }



    fun isCompleted(habitTime: Long, isoDate: String): Boolean{
        val data = preference.getString("habit_completions","{}")
        val root = JSONObject(data)
        val key = habitTime.toString()
        if(!root.has(key)) return false
        val obj = root.getJSONObject(key)
        return obj.optBoolean(isoDate, false)
    }

    fun delete(time: Long){

        val data = preference.getString("habits","[]")
        val currentData = JSONArray(data)
        val newJsonArray = JSONArray()
        //find time slot and delete it
        for(i in 0 until currentData.length()){
            val currentObject = currentData.getJSONObject(i)
            if(currentObject.getLong("time") != time){
                newJsonArray.put(currentObject)
            }
        }

        preferenceEditor.putString("habits",newJsonArray.toString())
        preferenceEditor.commit()

    }

}