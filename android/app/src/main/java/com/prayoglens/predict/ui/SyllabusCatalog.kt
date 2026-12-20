package com.prayoglens.predict.ui

import com.prayoglens.ncert.NcertTopic

enum class SyllabusLevel(val label: String) { SCHOOL("School"), JEE_NEET("JEE / NEET"), ENGINEERING("Engineering") }

enum class LinkedLab { BOUNCE, PENDULUM }

/** One offline micro-lesson. Mirrors web-sandbox/src/ncert/syllabus.ts; change both together. */
data class Lesson(
    val topic: NcertTopic,
    val title: String,
    val chapter: String,
    val level: SyllabusLevel,
    val examNote: String,
    val formulas: List<String>,
    val intuition: String,
    val commonMistake: String,
    /** Verbatim from fixtures/ncert_questions.json, so it always reads and solves. */
    val sampleQuestion: String,
    val linkedLab: LinkedLab?,
)

object SyllabusCatalog {
    /** Exhaustive `when`: adding an NcertTopic without a lesson fails to compile. */
    fun lesson(topic: NcertTopic): Lesson = when (topic) {
        NcertTopic.KINEMATICS_1D -> Lesson(
            topic = NcertTopic.KINEMATICS_1D,
            title = "Motion in a Straight Line",
            chapter = "Class 9–11 · Kinematics",
            level = SyllabusLevel.SCHOOL,
            examNote = "Class 9 and 11 core; the same three equations carry into JEE and B.Tech mechanics.",
            formulas = listOf("v = u + at", "s = ut + ½at²", "v² = u² + 2as"),
            intuition = "Constant acceleration means velocity changes by the same amount every second. Distance is the area under the velocity-time line, so it grows faster the longer you accelerate.",
            commonMistake = "Braking is negative acceleration: a car slowing from 20 m/s has a < 0, not a positive number.",
            sampleQuestion = "A car starts from rest and accelerates uniformly at 2 m/s² for 10 s. Find the distance covered and its final velocity.",
            linkedLab = null,
        )
        NcertTopic.FREE_FALL -> Lesson(
            topic = NcertTopic.FREE_FALL,
            title = "Free Fall",
            chapter = "Class 9–11 · Gravitation and kinematics",
            level = SyllabusLevel.SCHOOL,
            examNote = "Class 9 gravitation and Class 11 kinematics; air resistance is ignored.",
            formulas = listOf("v = gt", "h = ½gt²", "v² = 2gh"),
            intuition = "Gravity adds the same 9.8 m/s to your speed every second, whatever the mass. A dropped stone falls 4.9 m in the first second and 19.6 m by the end of the second.",
            commonMistake = "Heavier objects do not fall faster in air-free motion; and keep g positive if down is your positive direction.",
            sampleQuestion = "A stone is dropped from a height of 19.6 m. How long does it take to reach the ground?",
            linkedLab = LinkedLab.BOUNCE,
        )
        NcertTopic.PROJECTILE -> Lesson(
            topic = NcertTopic.PROJECTILE,
            title = "Projectile Motion",
            chapter = "Class 11 · Motion in a plane",
            level = SyllabusLevel.JEE_NEET,
            examNote = "Class 11 chapter 4; a high-frequency JEE Main and NEET topic.",
            formulas = listOf("T = 2u sinθ / g", "R = u² sin2θ / g", "H = u² sin²θ / 2g"),
            intuition = "Horizontal and vertical motion are independent: sideways speed stays constant while gravity alone bends the vertical motion. The path is a parabola, longest range at 45° on level ground.",
            commonMistake = "Split u into u cosθ and u sinθ first; using the full speed in the vertical equations is the classic slip.",
            sampleQuestion = "A ball is thrown with a speed of 20 m/s at an angle of 45° above the horizontal. Find the time of flight, the range and the maximum height.",
            linkedLab = null,
        )
        NcertTopic.SHM_PENDULUM -> Lesson(
            topic = NcertTopic.SHM_PENDULUM,
            title = "Simple Pendulum and SHM",
            chapter = "Class 11 · Oscillations",
            level = SyllabusLevel.ENGINEERING,
            examNote = "Class 11 oscillations; the same equation is the starting point for B.Tech vibrations.",
            formulas = listOf("T = 2π√(L/g)", "f = 1/T", "ω = 2πf"),
            intuition = "For small swings the restoring force is proportional to the displacement, so the period depends only on length and g, not on mass or amplitude. A longer string swings slower.",
            commonMistake = "The T = 2π√(L/g) formula holds only for small angles, and L is the length to the bob's centre, in metres.",
            sampleQuestion = "Find the time period of a simple pendulum of length 1 m. Take g = 9.8 m/s².",
            linkedLab = LinkedLab.PENDULUM,
        )
        NcertTopic.WORK_ENERGY -> Lesson(
            topic = NcertTopic.WORK_ENERGY,
            title = "Work, Energy and Power",
            chapter = "Class 9–11 · Work and energy",
            level = SyllabusLevel.SCHOOL,
            examNote = "Class 9 definitions, Class 11 work-energy theorem.",
            formulas = listOf("KE = ½mv²", "W = Fd cosθ", "P = W/t"),
            intuition = "Work is energy moved by a force along a distance, and kinetic energy is the work stored in motion. Doubling speed quadruples kinetic energy.",
            commonMistake = "Kinetic energy uses v², not v, and mass must be in kg (200 g is 0.2 kg).",
            sampleQuestion = "Find the kinetic energy of a 2 kg ball moving at 10 m/s.",
            linkedLab = LinkedLab.BOUNCE,
        )
        NcertTopic.CIRCULAR_MOTION -> Lesson(
            topic = NcertTopic.CIRCULAR_MOTION,
            title = "Uniform Circular Motion",
            chapter = "Class 11 · Motion in a plane",
            level = SyllabusLevel.JEE_NEET,
            examNote = "Class 11 chapters 4 and 5; feeds JEE banking and orbital problems.",
            formulas = listOf("a = v²/r", "ω = v/r", "T = 2πr/v"),
            intuition = "Speed is constant but the direction keeps changing, so the velocity changes and there is an acceleration pointing to the centre. Something must supply the inward force.",
            commonMistake = "There is no outward 'centrifugal' force in an inertial frame; the net force points to the centre.",
            sampleQuestion = "A car moves in a circle of radius 50 m with a speed of 10 m/s. Find its centripetal acceleration.",
            linkedLab = null,
        )
        NcertTopic.OPTICS_MIRROR -> Lesson(
            topic = NcertTopic.OPTICS_MIRROR,
            title = "Spherical Mirrors",
            chapter = "Class 10 · Light: reflection",
            level = SyllabusLevel.SCHOOL,
            examNote = "Class 10 light chapter; the sign convention is what boards test.",
            formulas = listOf("1/f = 1/v + 1/u", "m = −v/u", "f = R/2"),
            intuition = "A concave mirror bends parallel rays to a focus, so it can make real inverted images or magnified virtual ones. The image position follows from the mirror formula.",
            commonMistake = "Use the Cartesian sign convention: the object distance u is negative, and a concave mirror's f is negative.",
            sampleQuestion = "An object is placed 30 cm in front of a concave mirror of focal length 20 cm. Find the image distance.",
            linkedLab = null,
        )
        NcertTopic.OPTICS_LENS -> Lesson(
            topic = NcertTopic.OPTICS_LENS,
            title = "Thin Lenses",
            chapter = "Class 10 · Light: refraction",
            level = SyllabusLevel.SCHOOL,
            examNote = "Class 10 light chapter; Class 12 ray optics reuses it.",
            formulas = listOf("1/f = 1/v − 1/u", "m = v/u", "P = 1/f (f in metres)"),
            intuition = "A convex lens converges light, forming a real image when the object is beyond the focal length. The closer the object gets to f, the farther and larger the image.",
            commonMistake = "The lens formula is 1/v − 1/u (minus), unlike the mirror formula; and u is negative for a real object.",
            sampleQuestion = "An object is placed 30 cm in front of a convex lens of focal length 10 cm. Find the image distance and the magnification.",
            linkedLab = null,
        )
        NcertTopic.VECTORS -> Lesson(
            topic = NcertTopic.VECTORS,
            title = "Vector Addition",
            chapter = "Class 11 · Vectors",
            level = SyllabusLevel.ENGINEERING,
            examNote = "Class 11 chapter 3; the foundation for B.Tech statics and mechanics.",
            formulas = listOf("R = √(A² + B² + 2AB cosθ)", "tan α = B sinθ / (A + B cosθ)", "right angle: R = √(A² + B²)"),
            intuition = "Vectors add head to tail, so direction matters as much as size. Two forces pulling at right angles give a resultant shorter than their plain sum.",
            commonMistake = "Never add magnitudes directly unless the vectors point the same way (3 N + 4 N at 90° is 5 N, not 7 N).",
            sampleQuestion = "Two forces of 3 N and 4 N act at right angles to each other. Find the magnitude of the resultant force.",
            linkedLab = null,
        )
    }

    val all: List<Lesson> = NcertTopic.values().map(::lesson)
}
