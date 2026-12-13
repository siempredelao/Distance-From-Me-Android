/*
 * Copyright (c) 2026 David Aguiar Gonzalez
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package gc.david.dfm.core.coordinates.domain

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import kotlin.math.*

/**
 * Pure domain logic for distance calculations using Haversine formula.
 * Contains no formatting or presentation logic.
 * 
 * @see [Haversine formula](https://en.wikipedia.org/wiki/Haversine_formula)
 */
class DistanceCalculator {

    /**
     * Calculates distance between two coordinates using Haversine formula.
     * 
     * @param latitudeA Current position latitude in degrees.
     * @param longitudeA Current position longitude in degrees.
     * @param latitudeB Destination position latitude in degrees.
     * @param longitudeB Destination position longitude in degrees.
     * @return Distance in meters (raw value without formatting).
     */
    fun calculateDistance(
        latitudeA: Double,
        longitudeA: Double,
        latitudeB: Double,
        longitudeB: Double
    ): Double {
        val latitudeAInRadians = Math.toRadians(latitudeA)
        val longitudeAInRadians = Math.toRadians(longitudeA)
        val latitudeBInRadians = Math.toRadians(latitudeB)
        val longitudeBInRadians = Math.toRadians(longitudeB)
        val distanceLatitudes = latitudeBInRadians - latitudeAInRadians
        val distanceLongitudes = longitudeBInRadians - longitudeAInRadians
        val sinLatitude = sin(distanceLatitudes / 2)
        val sinLongitude = sin(distanceLongitudes / 2)
        val a = sinLatitude * sinLatitude + 
                cos(latitudeAInRadians) * cos(latitudeBInRadians) * (sinLongitude * sinLongitude)
        val c = 2 * asin(min(1.0, sqrt(a)))
        return EARTH_RADIUS_IN_METRES * c
    }

    /**
     * Calculates total distance for a path of coordinates.
     * Sums the distance between each consecutive pair of coordinates.
     * 
     * @param coordinates List of coordinates representing a path.
     * @return Total distance in meters (raw value without formatting).
     */
    fun calculateTotalDistance(coordinates: List<Coordinates>): Double {
        if (coordinates.size < 2) return 0.0
        var totalDistance = 0.0
        for (i in 0 until coordinates.size - 1) {
            totalDistance += calculateDistance(
                coordinates[i].latitude,
                coordinates[i].longitude,
                coordinates[i + 1].latitude,
                coordinates[i + 1].longitude
            )
        }
        return totalDistance
    }

    /**
     * Calculates the point reached by travelling [distanceInMetres] from [start] along a great circle, setting off
     * on [bearingInDegrees]. It is the direct problem on a sphere with the same radius as [calculateDistance], so
     * measuring from [start] to the result gives back [distanceInMetres].
     *
     * @param start Where the trip starts.
     * @param distanceInMetres Distance to travel in meters, from 0.
     * @param bearingInDegrees Initial bearing, clockwise from north: 0 is north, 90 east, 180 south, 270 west.
     * @return The destination, with its longitude in [-180, 180).
     */
    fun calculateDestination(start: Coordinates, distanceInMetres: Double, bearingInDegrees: Double): Coordinates {
        val angularDistance = distanceInMetres / EARTH_RADIUS_IN_METRES
        val bearing = Math.toRadians(bearingInDegrees)
        val startLatitude = Math.toRadians(start.latitude)
        val startLongitude = Math.toRadians(start.longitude)
        val sinLatitude = sin(startLatitude) * cos(angularDistance) +
                cos(startLatitude) * sin(angularDistance) * cos(bearing)
        // The rounding can leave it a hair outside what asin takes
        val latitude = asin(sinLatitude.coerceIn(-1.0, 1.0))
        val longitude = startLongitude + atan2(
            sin(bearing) * sin(angularDistance) * cos(startLatitude),
            cos(angularDistance) - sin(startLatitude) * sinLatitude
        )
        return Coordinates(Math.toDegrees(latitude), normaliseLongitude(Math.toDegrees(longitude)))
    }

    /** Whether the points have enough corners to enclose an area. Fewer than that are a point or a line. */
    fun canEnclose(points: List<Coordinates>) = points.size >= MIN_POINTS_OF_A_SHAPE

    /**
     * Calculates the perimeter of the shape that the points enclose: the legs from one point to the next, plus the
     * one that closes the shape, from the last point back to the first. The first point isn't repeated at the end.
     *
     * @param points The corners of the shape, in order.
     * @return Perimeter in meters, or 0 when there are fewer than 3 points, which enclose nothing.
     */
    fun calculatePerimeter(points: List<Coordinates>): Double {
        if (!canEnclose(points)) return 0.0

        return calculateTotalDistance(points + points.first())
    }

    /**
     * Calculates the area that the points enclose, on a sphere with the same radius as [calculateDistance] and with
     * great circle sides, like the legs of a distance. The shape is split into triangles that fan out from the first
     * point, and the area is the sum of their spherical excesses, with their signs (Van Oosterom and Strackee).
     * The first point isn't repeated at the end.
     *
     * It is meant for shapes smaller than a hemisphere, whichever way round they are drawn, and it works across the
     * antimeridian and over a pole. A shape whose sides cross each other adds up the areas of its loops with their
     * signs, so some of it cancels out.
     *
     * @param points The corners of the shape, in order.
     * @return Area in square meters, or 0 when there are fewer than 3 points, which enclose nothing.
     */
    fun calculateArea(points: List<Coordinates>): Double {
        if (!canEnclose(points)) return 0.0

        val vectors = points.map { it.toUnitVector() }
        val signedExcess = (1 until vectors.lastIndex).sumOf { index ->
            signedSphericalExcess(vectors.first(), vectors[index], vectors[index + 1])
        }
        return abs(signedExcess) * EARTH_RADIUS_IN_METRES * EARTH_RADIUS_IN_METRES
    }

    // The excess, in radians, of the spherical triangle with these corners: positive if it goes anticlockwise
    private fun signedSphericalExcess(a: UnitVector, b: UnitVector, c: UnitVector): Double =
        2 * atan2(a.dot(b.cross(c)), 1 + a.dot(b) + b.dot(c) + c.dot(a))

    private fun Coordinates.toUnitVector(): UnitVector {
        val latitude = Math.toRadians(latitude)
        val longitude = Math.toRadians(longitude)
        return UnitVector(cos(latitude) * cos(longitude), cos(latitude) * sin(longitude), sin(latitude))
    }

    // A point on the unit sphere, as the vector from its centre
    private class UnitVector(val x: Double, val y: Double, val z: Double) {

        fun dot(other: UnitVector) = x * other.x + y * other.y + z * other.z

        fun cross(other: UnitVector) =
            UnitVector(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)
    }

    // Wraps any longitude into [-180, 180), so a trip across the antimeridian comes out on the other side
    private fun normaliseLongitude(degrees: Double): Double = ((degrees + 180.0) % 360.0 + 360.0) % 360.0 - 180.0

    companion object {

        // The mean radius of the Earth
        private const val EARTH_RADIUS_IN_METRES = 6371000.0

        // Fewer corners than this enclose no area
        private const val MIN_POINTS_OF_A_SHAPE = 3
    }
}
