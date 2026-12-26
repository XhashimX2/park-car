package com.example.parkcar.data

import com.example.parkcar.model.LevelDef

data class AcademyMethod(
    val id: String,
    val name: String,
    val summary: String,
    val whenItFails: String,
    val referenceCue: String,
    val mirrorSequence: List<String>,
    val earlySteerError: String,
    val lateSteerError: String
)

data class AcademyScenario(
    val id: String,
    val title: String,
    val realWorldContext: String,
    val biggestHazard: String,
    val linkedLevelId: String,
    val methods: List<AcademyMethod>
)

object AcademyRepository {

    val scenarios: List<AcademyScenario> = listOf(
        AcademyScenario(
            id = "ac_basics",
            title = "Mirror & Creep Basics",
            realWorldContext = "Before tight city parking, master steering turns (2.7 lock-to-lock) and brake-only creep.",
            biggestHazard = "Over-correcting steering while moving too fast.",
            linkedLevelId = "lv_01_morning_curb",
            methods = listOf(
                AcademyMethod(
                    id = "m_seat_mirrors",
                    name = "Seat & 3-Mirror Setup",
                    summary = "Align driver height for hood visibility and dip right mirror to reveal the rear tire against the curb.",
                    whenItFails = "If left mirror shows too much sky or center mirror cuts off the rear window.",
                    referenceCue = "Center mirror frames rear glass; side mirrors barely show rear door handles.",
                    mirrorSequence = listOf("CENTER", "RIGHT", "LEFT", "SHOULDER"),
                    earlySteerError = "Looking down at pedals causes drifting across lanes.",
                    lateSteerError = "Forgetting to check left blind spot before swinging the nose out."
                )
            )
        ),
        AcademyScenario(
            id = "ac_parallel_r",
            title = "Parallel Park (Right)",
            realWorldContext = "Everyday curb parking between two cars on the right lane.",
            biggestHazard = "Front-right corner clipping the lead car while reversing.",
            linkedLevelId = "lv_02_big_neighbors",
            methods = listOf(
                AcademyMethod(
                    id = "m_3step",
                    name = "3-Step Standard",
                    summary = "Align bumpers → Full Right reverse until 45° → Straighten then Full Left to tuck the nose inside.",
                    whenItFails = "In ultra-tight bays (< +1.0m spare length) where a single swing hits the curb.",
                    referenceCue = "Stop beside front car's rear axle; start counter-steer once your nose clears its tail light.",
                    mirrorSequence = listOf("RIGHT", "SHOULDER", "LEFT", "RIGHT"),
                    earlySteerError = "Turning in too early drives the rear tire into the curb, leaving the nose sticking out.",
                    lateSteerError = "Turning in too late pushes the tail close to the rear car and leaves you far from the curb."
                ),
                AcademyMethod(
                    id = "m_45deg",
                    name = "45° Angle Method",
                    summary = "Hold straight briefly until your body hits a clean 45° line against the curb before straightening.",
                    whenItFails = "If the street lane is too narrow for the front bumper's outward swing.",
                    referenceCue = "When the rear car's headlights appear squarely inside your center mirror, straighten wheels.",
                    mirrorSequence = listOf("RIGHT", "CENTER", "LEFT"),
                    earlySteerError = "Stops short of 45° and floats 50+ cm away from the curb.",
                    lateSteerError = "Exceeds 55° and jams the rear wheel onto the curb stone."
                ),
                AcademyMethod(
                    id = "m_mirror_wheel",
                    name = "Mirror & Rear Wheel",
                    summary = "Dip right mirror to watch the rear tire physically glide toward the curb stone centimeter by centimeter.",
                    whenItFails = "At night on wet roads without backup lighting where reflections mask the curb.",
                    referenceCue = "Begin counter-steering left when the rear tire reads ~25 cm from the curb edge.",
                    mirrorSequence = listOf("RIGHT", "LEFT", "RIGHT"),
                    earlySteerError = "Leaves wide gap to the curb (> 35 cm).",
                    lateSteerError = "Tire scrubs or climbs the curb."
                ),
                AcademyMethod(
                    id = "m_shuffle",
                    name = "Shuffle Correct (Tight)",
                    summary = "Use short alternating reverse/forward swings to walk sideways into bays only 50 cm longer than your car.",
                    whenItFails = "Patience required — rushing causes contact on either bumper.",
                    referenceCue = "Stop ~15 cm before contact, turn lock to the opposite side before moving again.",
                    mirrorSequence = listOf("RIGHT", "CAMERA", "LEFT"),
                    earlySteerError = "Insufficient distance moved per swing wastes shifts.",
                    lateSteerError = "Ignoring front corner swing while focused on rear sensors."
                )
            )
        ),
        AcademyScenario(
            id = "ac_parallel_l",
            title = "Parallel Park (Left)",
            realWorldContext = "One-way streets where spaces open on the driver side curb.",
            biggestHazard = "Muscle memory turning the wrong direction on reflex.",
            linkedLevelId = "lv_04_left_side",
            methods = listOf(
                AcademyMethod(
                    id = "m_left_ref",
                    name = "Reference Point Mirror",
                    summary = "Align rear bumpers on the left, full LEFT lock into 45°, watch left tire in mirror, then full RIGHT.",
                    whenItFails = "Forgetting to check right mirror for nose swing into oncoming lane.",
                    referenceCue = "Lead car's rear corner centered in rear-left window starts your turn-in.",
                    mirrorSequence = listOf("LEFT", "RIGHT", "LEFT"),
                    earlySteerError = "Clips left curb early while nose projects rightward.",
                    lateSteerError = "Drifts far out toward right traffic."
                )
            )
        ),
        AcademyScenario(
            id = "ac_perp_rev",
            title = "Perpendicular Reverse",
            realWorldContext = "Multi-story malls and underground lots flanked by concrete pillars.",
            biggestHazard = "A-pillar hiding a concrete column near the bay corner.",
            linkedLevelId = "lv_05_mall_pillar",
            methods = listOf(
                AcademyMethod(
                    id = "m_cam_lines",
                    name = "Backup Camera Lines",
                    summary = "Swing wide past the bay, align bending guide lines squarely inside the painted lines, back straight in.",
                    whenItFails = "Relying purely on the rear screen blinds you to front bumper swing.",
                    referenceCue = "Line up yellow steering guide arcs inside the far bay border before committing.",
                    mirrorSequence = listOf("LEFT", "RIGHT", "CAMERA"),
                    earlySteerError = "Cuts inside corner and clips the concrete pillar.",
                    lateSteerError = "Overshoots the slot and forces a forward pull-up."
                ),
                AcademyMethod(
                    id = "m_shoulder",
                    name = "Shoulder & Mirror Check",
                    summary = "Sweep head over shoulder toward the bay while mirroring line distances equally on left and right mirrors.",
                    whenItFails = "In dark garages with poor side illumination.",
                    referenceCue = "Keep both bay stripes symmetric in the lower half of left & right mirrors.",
                    mirrorSequence = listOf("SHOULDER", "RIGHT", "LEFT", "CAMERA"),
                    earlySteerError = "Hugs the near car leaving no door clearance.",
                    lateSteerError = "Ends crooked toward the far line."
                )
            )
        ),
        AcademyScenario(
            id = "ac_angled",
            title = "45° Angled & Cones",
            realWorldContext = "Coastal lots and angled boulevard bays with cone borders.",
            biggestHazard = "Turning in too early and running over the inside lane cone.",
            linkedLevelId = "lv_08_coastal_45",
            methods = listOf(
                AcademyMethod(
                    id = "m_wide_arc",
                    name = "Wide Swing Pull-In",
                    summary = "Hold left edge of the lane, wait until your side mirror aligns with the bay entry line, then arc smoothly in.",
                    whenItFails = "Hugging the right curb before turning destroys your rear axle clearance.",
                    referenceCue = "Side mirror clears the first cone before turning smoothly right.",
                    mirrorSequence = listOf("RIGHT", "CENTER"),
                    earlySteerError = "Rear right tire clips the entry cone.",
                    lateSteerError = "Front bumper crosses into the adjacent lane."
                )
            )
        ),
        AcademyScenario(
            id = "ac_night_rain",
            title = "Night & Rain Reflections",
            realWorldContext = "Late-night wet streets where glare creates optical illusions.",
            biggestHazard = "Mistaking wet asphalt reflections for curb edges.",
            linkedLevelId = "lv_09_rainy_night",
            methods = listOf(
                AcademyMethod(
                    id = "m_slow_sensor",
                    name = "Creep & Stereo Sensors",
                    summary = "Wait for wiper sweep clarity, halve your speed, and verify mirror edges with directional ultrasonic pings.",
                    whenItFails = "Rushing between wiper passes causes blind mistakes.",
                    referenceCue = "Stop and double-check whenever sensor cadence passes the 60 cm beep tier.",
                    mirrorSequence = listOf("RIGHT", "CAMERA", "LEFT"),
                    earlySteerError = "Misjudging wet curb depth.",
                    lateSteerError = "Brake lag if approaching faster than 3 km/h."
                )
            )
        )
    )
}
