package com.example.data

import com.example.model.Station
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.InputStream

object StationParser {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, Station::class.java)
    private val adapter = moshi.adapter<List<Station>>(listType)

    fun parse(json: String): List<Station> =
        adapter.fromJson(json).orEmpty()

    fun parse(inputStream: InputStream): List<Station> =
        inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            parse(reader.readText())
        }
}
