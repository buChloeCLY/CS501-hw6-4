package com.example.ballgame

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sqrt

// Ball data class
data class Ball(
    var x: Float = 0f,
    var y: Float = 0f,
    val radius: Float = 25f
)

// Wall and obstacle in the maze
data class Wall(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

// Goal circle
data class Goal(
    val x: Float,
    val y: Float,
    val radius: Float = 30f
)

@Composable
fun GameScreen() {
    val context = LocalContext.current

    // Game state
    var ball by remember { mutableStateOf(Ball()) }
    var gameStarted by remember { mutableStateOf(false) }
    var gameWon by remember { mutableStateOf(false) }

    // Gyroscope velocity variables
    var gyroX by remember { mutableStateOf(0f) }
    var gyroY by remember { mutableStateOf(0f) }

    // Maze dimensions
    val mazeWidth = 600f
    val mazeHeight = 600f
    var mazeOffsetX by remember { mutableStateOf(0f) }
    var mazeOffsetY by remember { mutableStateOf(0f) }

    // Maze walls
    val walls = remember {
        listOf(
            // Border walls
            Wall(0f, 0f, 20f, mazeHeight),
            Wall(0f, 0f, mazeWidth, 20f),
            Wall(mazeWidth - 20f, 0f, 20f, mazeHeight),
            Wall(0f, mazeHeight - 20f, mazeWidth, 20f),

            // Inner obstacles
            Wall(80f, 80f, 150f, 20f),
            Wall(250f, 150f, 20f, 120f),
            Wall(150f, 250f, 120f, 20f),
            Wall(320f, 320f, 20f, 150f),
            Wall(400f, 80f, 20f, 200f),
            Wall(450f, 250f, 120f, 20f)
        )
    }

    // Goal target
    val goal = remember { Goal(500f, 500f, 30f) }

    // Access gyroscope
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }

    // Gyroscope listener
    val sensorListener = remember {
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    if (it.sensor.type == Sensor.TYPE_GYROSCOPE && gameStarted && !gameWon) {
                        gyroX += it.values[1] * 1.8f
                        gyroY += it.values[0] * 1.8f
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
    }

    // Register sensor while game is running
    LaunchedEffect(gameStarted) {
        if (gameStarted && !gameWon) {
            val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            gyro?.let {
                sensorManager.registerListener(
                    sensorListener,
                    it,
                    SensorManager.SENSOR_DELAY_GAME
                )
            }
        } else {
            sensorManager.unregisterListener(sensorListener)
        }
    }

    // Ensure cleanup
    DisposableEffect(Unit) {
        onDispose {
            sensorManager.unregisterListener(sensorListener)
        }
    }

    // Game loop
    LaunchedEffect(gameStarted, gameWon) {
        while (true) {
            if (gameStarted && !gameWon) {
                gyroX *= 0.92f
                gyroY *= 0.92f

                // New position
                val newX = ball.x + gyroX * 0.8f
                val newY = ball.y + gyroY * 0.8f

                var finalX = newX
                var finalY = newY

                var collisionX = false
                var collisionY = false

                // Check all walls for collision
                walls.forEach { wall ->
                    val wallAbsX = wall.x + mazeOffsetX
                    val wallAbsY = wall.y + mazeOffsetY

                    val hit =
                        finalX + ball.radius > wallAbsX &&
                                finalX - ball.radius < wallAbsX + wall.width &&
                                finalY + ball.radius > wallAbsY &&
                                finalY - ball.radius < wallAbsY + wall.height

                    if (hit) {
                        // Determine collision direction
                        if (abs(finalX - ball.x) > abs(finalY - ball.y)) {
                            collisionX = true
                        } else {
                            collisionY = true
                        }
                    }
                }

                // Apply movement unless blocked
                if (!collisionX) ball = ball.copy(x = finalX)
                if (!collisionY) ball = ball.copy(y = finalY)

                // Keep ball inside maze rectangle
                ball = ball.copy(
                    x = ball.x.coerceIn(mazeOffsetX + ball.radius, mazeOffsetX + mazeWidth - ball.radius),
                    y = ball.y.coerceIn(mazeOffsetY + ball.radius, mazeOffsetY + mazeHeight - ball.radius)
                )

                // Check win
                val goalAbsX = goal.x + mazeOffsetX
                val goalAbsY = goal.y + mazeOffsetY

                val dist = sqrt(
                    (ball.x - goalAbsX) * (ball.x - goalAbsX) +
                            (ball.y - goalAbsY) * (ball.y - goalAbsY)
                )

                if (dist < goal.radius + ball.radius) {
                    gameWon = true
                    sensorManager.unregisterListener(sensorListener)
                }
            }

            kotlinx.coroutines.delay(16)
        }
    }

    // UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E1E))
    ) {

        // Draw maze and ball
        Canvas(modifier = Modifier.fillMaxSize()) {

            mazeOffsetX = (size.width - mazeWidth) / 2f
            mazeOffsetY = (size.height - mazeHeight) / 2f - 30f

            // Initialize ball position
            if (ball.x == 0f) {
                ball = ball.copy(
                    x = mazeOffsetX + 40f,
                    y = mazeOffsetY + 40f
                )
            }

            // Draw walls
            walls.forEach { wall ->
                drawRect(
                    color = Color(0xFF4CAF50),
                    topLeft = Offset(wall.x + mazeOffsetX, wall.y + mazeOffsetY),
                    size = Size(wall.width, wall.height)
                )
            }

            // Draw goal
            drawCircle(
                color = Color(0xFFFF9800),
                center = Offset(goal.x + mazeOffsetX, goal.y + mazeOffsetY),
                radius = goal.radius,
                style = Stroke(width = 4f)
            )

            // Draw ball
            drawCircle(
                color = Color(0xFF2196F3),
                center = Offset(ball.x, ball.y),
                radius = ball.radius
            )
        }

        // Text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "Gyroscope Ball Game",
                color = Color.White,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            Text(
                text = "Goal: Move the blue ball to the orange circle",
                color = Color(0xFFFF9800),
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
            )

            Text(
                text = "Tilt the phone to move the ball",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 70.dp)
            )

            // Start button
            if (!gameStarted) {
                Text(
                    text = "Tap to start",
                    color = Color.White,
                    fontSize = 24.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 80.dp)
                        .clickable {
                            gameStarted = true
                        }
                )
            }
            // Win screen
            else if (gameWon) {
                Text(
                    text = "You win. Tap to play again.",
                    color = Color.Yellow,
                    fontSize = 24.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 80.dp)
                        .clickable {
                            gameWon = false
                            gameStarted = true
                            ball = ball.copy(
                                x = mazeOffsetX + 40f,
                                y = mazeOffsetY + 40f
                            )
                        }
                )
            }
            // Game running
            else {
                Text(
                    text = "Game running. Tilt to move.",
                    color = Color.Green,
                    fontSize = 18.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 80.dp)
                )
            }
        }

        if (!gameStarted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { gameStarted = true }
            )
        }
    }
}
