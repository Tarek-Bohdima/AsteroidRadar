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

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Retrofit service for the Astronomy Picture of the Day (Issue #346).
 *
 * APOD moved off `api.nasa.gov/planetary/apod` (that proxy now 503s
 * permanently) to the `science.nasa.gov` WordPress REST host. This service has
 * its own Retrofit (base URL `Constants.APOD_BASE_URL`) built in
 * `di/NetworkModule.kt`, separate from the NeoWs `AsteroidService` which stays
 * on `api.nasa.gov`.
 *
 * The endpoint returns a JSON **array** (newest first); callers take the first
 * element. No API key is required by this host.
 */
interface ApodService {
    @GET("apod-basic/")
    suspend fun getImageOfDay(
        @Query("per_page") perPage: Int = 1,
    ): List<ApodBasicItem>
}
