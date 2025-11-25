package com.example.ballgame

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.example.ballgame.ui.theme.BallGameTheme
import kotlin.math.pow
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    // sensor stuff
    private lateinit var sensorManager : SensorManager
    private var gyroscope : Sensor? = null
    private var _gx by mutableFloatStateOf(0f)
    private var _gy by mutableFloatStateOf(0f)
    private var _gz by mutableFloatStateOf(0f)
    private var _accuracy by mutableStateOf("Unknown")

    private var lastTimestamp = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // initialize sensor stuff
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        enableEdgeToEdge()
        setContent {
            BallGameTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
//                    Greeting(
//                        name = "Android",
//                        modifier = Modifier.padding(innerPadding)
//                    )
                    GameScreen(_gx, _gy)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gyroscope?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                val dt = if (lastTimestamp == 0L) {
                    0f
                } else {
                    (event.timestamp - lastTimestamp) / 1_000_000_000f
                }
                lastTimestamp = event.timestamp
                _gx += it.values[0] * dt
                _gy += it.values[1] * dt
                _gz += it.values[2] * dt

                // clamp
                _gx *= 0.9f
                _gy *= 0.9f
                _gz *= 0.9f
            }

        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        _accuracy = when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High"
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium"
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low"
            SensorManager.SENSOR_STATUS_UNRELIABLE -> "Unreliable"
            else -> "Unknown"
        }
    }

}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    BallGameTheme {
        Greeting("Android")
    }
}

//Create a simple game where a ball moves on the screen based on the phone’s tilt.
//•	Use the gyroscope to detect phone tilt.
//•	Move a circle (ball) across the screen based on tilt direction.
//•	Add walls and obstacles for a simple maze game.
//HINT: Use Canvas drawing

// the ui
@Composable
fun GameScreen(gx : Float, gy : Float) {
    var x by rememberSaveable { mutableStateOf(200f) }
    var y by rememberSaveable { mutableStateOf(200f) }
    var ballRad = 40f
    val walls = listOf( // my god this maze was so heinous to make
        Rect(90f, 300f, 140f, 1000f),
        Rect(300f, 300f, 1000f, 350f),
        Rect(90f, 500f, 300f, 550f),
        Rect(450f, 300f, 500f, 600f),
        Rect(250f, 550f, 300f, 800f),
        Rect(450f, 600f, 600f, 650f),
        Rect(750f, 300f, 800f, 450f),
        Rect(650f, 450f, 800f, 500f),
        Rect(90f, 1000f, 1000f, 1050f),
        Rect(950f, 300f, 1000f, 850f),
        Rect(250f, 800f, 600f, 850f),
        Rect(800f, 700f, 1000f, 750f),
        Rect(750f, 650f, 800f, 850f),
        )

    Canvas(
        modifier = Modifier.fillMaxSize()
            .background(Color.Black)
    )
    {
        val sens = 50f // how sensitive ball's movement is -> made it very low, so its less reactive, probably better way but this works
        val dx = gy * sens
        val dy = (-1 * gx) * sens

        x = (x + dx).coerceIn(ballRad, size.width - ballRad)
        y = (y + dy).coerceIn(ballRad, size.height - ballRad)

        for (wall in walls) {
            if (detectCollision(x, y, ballRad, wall)) {
                // handle collision/bounce off
                when {
                    x < wall.left -> x = wall.left - ballRad
                    x > wall.right -> x = wall.right + ballRad
                    y < wall.top -> y = wall.top - ballRad
                    y > wall.bottom -> y = wall.bottom + ballRad
                }
            }
        }

        for (wall in walls) {
            drawRect(
                color = Color.Gray,
                topLeft = Offset(wall.left, wall.top),
                size = androidx.compose.ui.geometry.Size(wall.width, wall.height)
            )
        }
        drawCircle(
            color = Color.Cyan,
            radius = ballRad,
            center = Offset(x, y)
        )
    }

}

// helper to determine if ball collides with wall
// using bounding sphere logic like from 480
private fun detectCollision(cx: Float, cy: Float, r: Float, rect: Rect) : Boolean {
    val px = maxOf(rect.left, minOf(cx, rect.right))
    val py = maxOf(rect.top, minOf(cy, rect.bottom))
    val dx = cx - px
    val dy = cy - py
    val dist = sqrt(dx * dx + dy * dy)
    return (dist < r) // if distance between closest point is less than rad, then have to collide

}


