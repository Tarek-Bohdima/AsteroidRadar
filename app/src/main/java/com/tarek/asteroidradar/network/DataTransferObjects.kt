/*
 * MIT License Copyright (c) 2021. Tarek Bohdima
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is furnished to do
 * so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *
 * This project was submitted by Tarek Bohdima as part of the Android Kotlin
 * Developer Nanodegree At Udacity. As part of Udacity Honor code, your
 * submissions must be your own work, hence submitting this project as yours will
 * cause you to break the Udacity Honor Code and the suspension of your account.
 * I, the author of the project, allow you to check the code as a reference, but
 * if you submit it, it's your own responsibility if you get expelled.
 */
package com.tarek.asteroidradar.network

import com.tarek.asteroidradar.database.DatabaseAsteroid
import com.tarek.asteroidradar.database.DatabasePictureOfDay
import com.tarek.asteroidradar.domain.Asteroid
import com.tarek.asteroidradar.domain.PictureOfDay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ImageOfTheDay(
    @SerialName("media_type")
    val mediaType: String,
    val title: String,
    val url: String,
)

/**
 * APOD item from the `science.nasa.gov/wp-json/wp/v2/apod-basic/` endpoint
 * (Issue #346). Differs from the old `planetary/apod` schema:
 * - the response is an array; callers take `[0]`.
 * - `url` here is the **article page**, not the image; `hdurl` is the direct
 *   image asset. See [toImageOfTheDay].
 *
 * `ignoreUnknownKeys = true` (NetworkModule's Json) drops the many extra WP
 * fields (`date`, `explanation`, `copyright`, `permalink`, `post_id`, …).
 */
@Serializable
data class ApodBasicItem(
    @SerialName("media_type")
    val mediaType: String,
    val title: String,
    val url: String,
    val hdurl: String? = null,
)

/**
 * Maps the WP APOD item into the app's canonical [ImageOfTheDay].
 *
 * On image days the direct asset is `hdurl` (the WP `url` is an article page),
 * so Coil must load `hdurl` — falling back to `url` when `hdurl` is blank/absent
 * (which can happen on multi-image days). On video days the openable `url` is
 * kept as-is so MainScreen's `ACTION_VIEW` affordance still works.
 */
fun ApodBasicItem.toImageOfTheDay(): ImageOfTheDay =
    ImageOfTheDay(
        mediaType = mediaType,
        title = title,
        url =
            if (mediaType == "image") {
                hdurl?.takeIf { it.isNotBlank() } ?: url
            } else {
                url
            },
    )

fun ImageOfTheDay.asDomainModel(): PictureOfDay =
    PictureOfDay(
        mediaType = this.mediaType,
        title = this.title,
        url = this.url,
    )

fun ImageOfTheDay.asDatabaseModel(): DatabasePictureOfDay =
    DatabasePictureOfDay(
        mediaType = mediaType,
        title = title,
        url = url,
    )

fun List<Asteroid>.asDatabaseModel(): Array<DatabaseAsteroid> =
    map {
        DatabaseAsteroid(
            id = it.id,
            codename = it.codename,
            closeApproachDate = it.closeApproachDate,
            absoluteMagnitude = it.absoluteMagnitude,
            estimatedDiameter = it.estimatedDiameter,
            relativeVelocity = it.relativeVelocity,
            distanceFromEarth = it.distanceFromEarth,
            isPotentiallyHazardous = it.isPotentiallyHazardous,
        )
    }.toTypedArray()
