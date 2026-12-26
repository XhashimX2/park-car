package com.example.parkcar.data

import com.example.parkcar.model.BayType
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.DrivingControlMode
import com.example.parkcar.model.EnvironmentType
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.ParkingBay
import com.example.parkcar.model.TimeOfDay
import com.example.parkcar.model.VehicleType
import com.example.parkcar.model.WeatherType
import kotlin.math.PI

object LevelRepository {

    val campaignLevels: List<LevelDef> by lazy {
        listOf(
            // 1. Wide Residential Parallel Right — effortless learning feel
            parallelStage(
                id = "lv_01_morning_curb",
                index = 1,
                title = "Morning Curb",
                subtitle = "Wide parallel bay • +2.80m spare length",
                env = EnvironmentType.RESIDENTIAL,
                time = TimeOfDay.DAWN,
                weather = WeatherType.CLEAR,
                gapLengthM = 7.50f,
                side = 1,
                frontCar = VehicleType.HATCHBACK,
                rearCar = VehicleType.SEDAN,
                frontPaint = CarPaint.PEARL,
                rearPaint = CarPaint.SILVER,
                startOffsetX = 3.9f,
                startOffsetY = -2.75f,
                slope = 0f,
                maxShifts = 3,
                maxCurbCm = 28f,
                tip = "Align alongside the pearl hatchback, then reverse at full right lock until 45°."
            ),
            // 2. Long Vehicles Parallel — teaches reading SUV & Pickup overhang
            parallelStage(
                id = "lv_02_big_neighbors",
                index = 2,
                title = "Heavy Neighbors",
                subtitle = "SUV & Pickup blind your sightline • 6.50m bay",
                env = EnvironmentType.CITY,
                time = TimeOfDay.NOON,
                weather = WeatherType.CLEAR,
                gapLengthM = 6.50f,
                side = 1,
                frontCar = VehicleType.PICKUP,
                rearCar = VehicleType.SUV,
                frontPaint = CarPaint.AMBER,
                rearPaint = CarPaint.OBSIDIAN,
                startOffsetX = 4.5f,
                startOffsetY = -2.85f,
                slope = 0f,
                maxShifts = 3,
                maxCurbCm = 24f,
                addProps = true,
                tip = "A long pickup's rear bumper sticks farther out. Trust the live mirror and corner sensors."
            ),
            // 3. Gentle Slope Parallel — teaches hill hold & brake creep
            parallelStage(
                id = "lv_03_hillside_stop",
                index = 3,
                title = "Hillside Curb",
                subtitle = "Gentle uphill slope • Brake-creep balance",
                env = EnvironmentType.RESIDENTIAL,
                time = TimeOfDay.SUNSET,
                weather = WeatherType.CLOUDY,
                gapLengthM = 6.30f,
                side = 1,
                frontCar = VehicleType.SEDAN,
                rearCar = VehicleType.HATCHBACK,
                frontPaint = CarPaint.EMERALD,
                rearPaint = CarPaint.CRIMSON,
                startOffsetX = 3.8f,
                startOffsetY = -2.8f,
                slope = 0.045f,
                maxShifts = 3,
                maxCurbCm = 24f,
                tip = "Hold the brake when shifting between D and R so the car won't roll down the slope."
            ),
            // 4. One-Way Parallel LEFT — flips hand-eye coordination!
            parallelStage(
                id = "lv_04_left_side",
                index = 4,
                title = "One-Way Left",
                subtitle = "Left-side parallel bay • Flip your instincts",
                env = EnvironmentType.CITY,
                time = TimeOfDay.SUNSET,
                weather = WeatherType.CLEAR,
                gapLengthM = 6.10f,
                side = -1,
                frontCar = VehicleType.SEDAN,
                rearCar = VehicleType.SUV,
                frontPaint = CarPaint.SLATE_BLUE,
                rearPaint = CarPaint.PEARL,
                startOffsetX = 4.0f,
                startOffsetY = 2.85f,
                slope = 0f,
                maxShifts = 3,
                maxCurbCm = 23f,
                addProps = true,
                tip = "Mirror your technique: reverse turning FULL LEFT first, then counter-steer RIGHT."
            ),
            // 5. Multi-Story Mall Perpendicular Reverse between concrete pillars!
            buildMallPerpReverse(
                id = "lv_05_mall_pillar",
                index = 5,
                title = "Mall Level 2",
                subtitle = "Perpendicular reverse beside concrete pillar",
                env = EnvironmentType.MALL,
                time = TimeOfDay.NOON,
                weather = WeatherType.CLEAR
            ),
            // 6. Underground Garage Midnight — headlights, echo & backup camera
            buildMallPerpReverse(
                id = "lv_06_underground",
                index = 6,
                title = "Sublevel B3",
                subtitle = "Midnight garage • Headlights & garage echo",
                env = EnvironmentType.UNDERGROUND,
                time = TimeOfDay.NIGHT,
                weather = WeatherType.FOG
            ),
            // 7. Old Town Narrow Stone Alley
            parallelStage(
                id = "lv_07_old_town",
                index = 7,
                title = "Stone Alley",
                subtitle = "Tight medieval street • Stone wall margin",
                env = EnvironmentType.OLD_TOWN,
                time = TimeOfDay.DAWN,
                weather = WeatherType.CLOUDY,
                gapLengthM = 5.85f,
                side = 1,
                frontCar = VehicleType.SEDAN,
                rearCar = VehicleType.SEDAN,
                frontPaint = CarPaint.CRIMSON,
                rearPaint = CarPaint.SILVER,
                startOffsetX = 3.9f,
                startOffsetY = -2.55f,
                slope = 0f,
                maxShifts = 3,
                maxCurbCm = 20f,
                tightWall = true,
                tip = "Narrow lane! Avoid over-swinging your nose toward the opposite stone wall."
            ),
            // 8. Coastal Lot 45° Angled Cones
            buildAngled45Stage(
                id = "lv_08_coastal_45",
                index = 8,
                title = "Coastal 45°",
                subtitle = "Angled bay lined with orange cones",
                env = EnvironmentType.BEACH,
                time = TimeOfDay.SUNSET,
                weather = WeatherType.CLEAR
            ),
            // 9. Rainy Night Reflections
            parallelStage(
                id = "lv_09_rainy_night",
                index = 9,
                title = "Midnight Rain",
                subtitle = "Wet asphalt glare & moving wipers • 5.65m",
                env = EnvironmentType.CITY,
                time = TimeOfDay.NIGHT,
                weather = WeatherType.RAIN,
                gapLengthM = 5.65f,
                side = 1,
                frontCar = VehicleType.SUV,
                rearCar = VehicleType.SEDAN,
                frontPaint = CarPaint.OBSIDIAN,
                rearPaint = CarPaint.AMBER,
                startOffsetX = 4.2f,
                startOffsetY = -2.85f,
                slope = 0f,
                maxShifts = 3,
                maxCurbCm = 20f,
                addProps = true,
                tip = "Wet pavement reflects streetlights like fake lines — verify your curb with the right mirror."
            ),
            // 10. Expert Tight Parallel (+0.50m total margin!)
            parallelStage(
                id = "lv_10_master_slot",
                index = 10,
                title = "Master Slot",
                subtitle = "Expert +0.52m parallel challenge • 5.22m bay",
                env = EnvironmentType.CITY,
                time = TimeOfDay.DAWN,
                weather = WeatherType.CLEAR,
                gapLengthM = 5.22f,
                side = 1,
                frontCar = VehicleType.SUV,
                rearCar = VehicleType.PICKUP,
                frontPaint = CarPaint.PEARL,
                rearPaint = CarPaint.COBALT,
                startOffsetX = 4.0f,
                startOffsetY = -2.7f,
                slope = 0f,
                maxShifts = 5,
                maxCurbCm = 18f,
                addProps = true,
                recommendedControl = DrivingControlMode.TWO_BUTTON,
                tip = "Every centimeter counts! Try 2-Button Direct mode for pinpoint shuffle corrections."
            )
        )
    }

    private fun parallelStage(
        id: String,
        index: Int,
        title: String,
        subtitle: String,
        env: EnvironmentType,
        time: TimeOfDay,
        weather: WeatherType,
        gapLengthM: Float,
        side: Int, // +1 right (+Y curb), -1 left (-Y curb)
        frontCar: VehicleType,
        rearCar: VehicleType,
        frontPaint: CarPaint,
        rearPaint: CarPaint,
        startOffsetX: Float,
        startOffsetY: Float,
        slope: Float,
        maxShifts: Int,
        maxCurbCm: Float,
        addProps: Boolean = false,
        tightWall: Boolean = false,
        recommendedControl: DrivingControlMode = DrivingControlMode.GEARS,
        tip: String
    ): LevelDef {
        val bayWidth = 2.26f
        val bayCenterY = side * 2.18f
        val curbY = bayCenterY + side * (bayWidth * 0.5f + 0.55f)
        val frontCenterX = gapLengthM * 0.5f + frontCar.lengthM * 0.5f
        val rearCenterX = -(gapLengthM * 0.5f + rearCar.lengthM * 0.5f)

        val obs = mutableListOf<Obstacle>(
            Obstacle(
                id = "${id}_front",
                kind = ObstacleKind.VEHICLE,
                x = frontCenterX,
                y = bayCenterY,
                length = frontCar.lengthM,
                width = frontCar.bodyWidthM,
                yaw = 0f,
                height = frontCar.heightM,
                vehicleType = frontCar,
                paint = frontPaint,
                label = "Front ${frontCar.displayName}"
            ),
            Obstacle(
                id = "${id}_rear",
                kind = ObstacleKind.VEHICLE,
                x = rearCenterX,
                y = bayCenterY,
                length = rearCar.lengthM,
                width = rearCar.bodyWidthM,
                yaw = 0f,
                height = rearCar.heightM,
                vehicleType = rearCar,
                paint = rearPaint,
                label = "Rear ${rearCar.displayName}"
            ),
            Obstacle(
                id = "${id}_curb",
                kind = ObstacleKind.CURB,
                x = 0f,
                y = curbY,
                length = 34f,
                width = 1.1f,
                height = 0.18f,
                label = if (side > 0) "Right Curb" else "Left Curb"
            )
        )

        // Opposite street wall / curb boundary
        val oppY = if (tightWall) -side * 3.15f else -side * 5.2f
        obs.add(
            Obstacle(
                id = "${id}_opp_wall",
                kind = if (tightWall) ObstacleKind.WALL else ObstacleKind.CURB,
                x = 0f,
                y = oppY,
                length = 34f,
                width = 1.0f,
                height = if (tightWall) 3.2f else 0.16f,
                label = if (tightWall) "Stone Wall" else "Opposite Curb"
            )
        )

        if (addProps) {
            val sidewalkY = curbY + side * 1.1f
            obs.add(
                Obstacle(
                    id = "${id}_lamp1",
                    kind = ObstacleKind.LAMP,
                    x = frontCenterX + 3.2f,
                    y = sidewalkY,
                    length = 0.34f,
                    width = 0.34f,
                    height = 4.2f,
                    label = "Lamp Post"
                )
            )
            obs.add(
                Obstacle(
                    id = "${id}_tree1",
                    kind = ObstacleKind.TREE,
                    x = rearCenterX - 3.6f,
                    y = sidewalkY + side * 0.4f,
                    length = 0.9f,
                    width = 0.9f,
                    height = 3.8f,
                    label = "Street Tree"
                )
            )
        }

        // Subtle parked outer cars for rich street feeling
        obs.add(
            Obstacle(
                id = "${id}_far_front",
                kind = ObstacleKind.VEHICLE,
                x = frontCenterX + frontCar.lengthM + 2.4f,
                y = bayCenterY,
                length = 4.2f,
                width = 1.78f,
                vehicleType = VehicleType.HATCHBACK,
                paint = CarPaint.SILVER,
                label = "Parked Car"
            )
        )

        return LevelDef(
            id = id,
            index = index,
            title = title,
            subtitle = subtitle,
            environment = env,
            defaultTime = time,
            defaultWeather = weather,
            bay = ParkingBay(
                centerX = 0f,
                centerY = bayCenterY,
                length = gapLengthM,
                width = bayWidth,
                targetYaw = 0f,
                bayType = if (side > 0) BayType.PARALLEL_RIGHT else BayType.PARALLEL_LEFT,
                curbSide = side
            ),
            startPose = CarPose(
                x = startOffsetX,
                y = bayCenterY + startOffsetY,
                yaw = 0f
            ),
            obstacles = obs,
            slopeGrade = slope,
            maxShiftsForThreeStars = maxShifts,
            maxCurbCmForThreeStars = maxCurbCm,
            streetHalfWidth = if (tightWall) 3.1f else 4.8f,
            recommendedControl = recommendedControl,
            teachingTip = tip
        )
    }

    private fun buildMallPerpReverse(
        id: String,
        index: Int,
        title: String,
        subtitle: String,
        env: EnvironmentType,
        time: TimeOfDay,
        weather: WeatherType
    ): LevelDef {
        val bayY = 3.4f
        val yawIn = (-PI / 2.0).toFloat() // nose faces UP toward aisle after backing in!
        val obs = mutableListOf(
            Obstacle(
                id = "${id}_left_car",
                kind = ObstacleKind.VEHICLE,
                x = -2.85f,
                y = bayY,
                length = VehicleType.SUV.lengthM,
                width = VehicleType.SUV.bodyWidthM,
                yaw = yawIn,
                height = 1.78f,
                vehicleType = VehicleType.SUV,
                paint = CarPaint.PEARL,
                label = "Left SUV"
            ),
            Obstacle(
                id = "${id}_right_car",
                kind = ObstacleKind.VEHICLE,
                x = 2.85f,
                y = bayY,
                length = VehicleType.SEDAN.lengthM,
                width = VehicleType.SEDAN.bodyWidthM,
                yaw = yawIn,
                height = 1.44f,
                vehicleType = VehicleType.SEDAN,
                paint = CarPaint.CRIMSON,
                label = "Right Sedan"
            ),
            Obstacle(
                id = "${id}_pillar",
                kind = ObstacleKind.PILLAR,
                x = -1.62f,
                y = 1.45f,
                length = 0.62f,
                width = 0.62f,
                height = 3.2f,
                label = "Concrete Pillar"
            ),
            Obstacle(
                id = "${id}_back_wall",
                kind = ObstacleKind.WALL,
                x = 0f,
                y = 6.35f,
                length = 26f,
                width = 0.9f,
                height = 3.2f,
                label = "Back Wall"
            ),
            Obstacle(
                id = "${id}_front_wall",
                kind = ObstacleKind.WALL,
                x = 0f,
                y = -6.2f,
                length = 26f,
                width = 0.9f,
                height = 3.2f,
                label = "Opposite Wall"
            )
        )
        return LevelDef(
            id = id,
            index = index,
            title = title,
            subtitle = subtitle,
            environment = env,
            defaultTime = time,
            defaultWeather = weather,
            bay = ParkingBay(
                centerX = 0f,
                centerY = bayY,
                length = 5.20f,
                width = 2.65f,
                targetYaw = yawIn,
                bayType = BayType.PERP_REVERSE,
                curbSide = 0
            ),
            startPose = CarPose(x = 3.8f, y = -2.4f, yaw = 0f),
            obstacles = obs,
            maxShiftsForThreeStars = 2,
            maxCurbCmForThreeStars = 30f,
            streetHalfWidth = 5.6f,
            teachingTip = "Watch the concrete pillar on the front-left corner of the bay — swing wide before reversing!"
        )
    }

    private fun buildAngled45Stage(
        id: String,
        index: Int,
        title: String,
        subtitle: String,
        env: EnvironmentType,
        time: TimeOfDay,
        weather: WeatherType
    ): LevelDef {
        val bayYaw = (PI / 4.0).toFloat() // 45 deg pull-in toward right curb
        val bayX = 0f
        val bayY = 2.9f
        val obs = mutableListOf(
            Obstacle(
                id = "${id}_car_l",
                kind = ObstacleKind.VEHICLE,
                x = -3.3f,
                y = 2.9f,
                length = VehicleType.SEDAN.lengthM,
                width = VehicleType.SEDAN.bodyWidthM,
                yaw = bayYaw,
                vehicleType = VehicleType.SEDAN,
                paint = CarPaint.SILVER,
                label = "Left Sedan"
            ),
            Obstacle(
                id = "${id}_car_r",
                kind = ObstacleKind.VEHICLE,
                x = 3.3f,
                y = 2.9f,
                length = VehicleType.HATCHBACK.lengthM,
                width = VehicleType.HATCHBACK.bodyWidthM,
                yaw = bayYaw,
                vehicleType = VehicleType.HATCHBACK,
                paint = CarPaint.AMBER,
                label = "Right Hatchback"
            ),
            Obstacle(
                id = "${id}_curb",
                kind = ObstacleKind.CURB,
                x = 0f,
                y = 5.6f,
                length = 30f,
                width = 1.0f,
                height = 0.18f,
                label = "Beach Curb"
            )
        )
        // Orange cone lane border
        listOf(-1.65f, 1.65f).forEachIndexed { i, dx ->
            obs.add(Obstacle("${id}_cone_a$i", ObstacleKind.CONE, dx - 1.1f, 1.55f, 0.36f, 0.36f, height = 0.65f, label = "Cone"))
            obs.add(Obstacle("${id}_cone_b$i", ObstacleKind.CONE, dx + 0.9f, 3.65f, 0.36f, 0.36f, height = 0.65f, label = "Cone"))
        }
        return LevelDef(
            id = id,
            index = index,
            title = title,
            subtitle = subtitle,
            environment = env,
            defaultTime = time,
            defaultWeather = weather,
            bay = ParkingBay(
                centerX = bayX,
                centerY = bayY,
                length = 5.30f,
                width = 2.60f,
                targetYaw = bayYaw,
                bayType = BayType.ANGLED_45,
                curbSide = 0
            ),
            startPose = CarPose(x = -6.8f, y = -2.2f, yaw = 0f),
            obstacles = obs,
            maxShiftsForThreeStars = 2,
            maxCurbCmForThreeStars = 26f,
            streetHalfWidth = 5.5f,
            teachingTip = "Stay wide toward the left side of the lane before swinging right into the 45° slot."
        )
    }

    /** Empty sandbox canvas template for the Map Editor. */
    fun emptyCustomTemplate(): LevelDef = LevelDef(
        id = "custom_${System.currentTimeMillis()}",
        index = 99,
        title = "My Custom Street",
        subtitle = "Custom Map Editor Creation",
        environment = EnvironmentType.RESIDENTIAL,
        defaultTime = TimeOfDay.NOON,
        defaultWeather = WeatherType.CLEAR,
        bay = ParkingBay(centerX = 0f, centerY = 2.2f, length = 6.2f, width = 2.3f, targetYaw = 0f, bayType = BayType.PARALLEL_RIGHT, curbSide = 1),
        startPose = CarPose(x = 3.8f, y = -0.6f, yaw = 0f),
        obstacles = listOf(
            Obstacle("c_front", ObstacleKind.VEHICLE, 5.45f, 2.2f, 4.7f, 1.82f, 0f, vehicleType = VehicleType.SEDAN, paint = CarPaint.PEARL, label = "Front Sedan"),
            Obstacle("c_rear", ObstacleKind.VEHICLE, -5.45f, 2.2f, 4.7f, 1.82f, 0f, vehicleType = VehicleType.SEDAN, paint = CarPaint.SILVER, label = "Rear Sedan"),
            Obstacle("c_curb", ObstacleKind.CURB, 0f, 3.85f, 32f, 1.0f, 0f, height = 0.18f, label = "Right Curb")
        ),
        isCustom = true,
        teachingTip = "Custom scenario built in Map Editor."
    )
}
