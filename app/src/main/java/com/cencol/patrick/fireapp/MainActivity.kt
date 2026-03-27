package com.cencol.patrick.fireapp

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cencol.patrick.fireapp.ui.theme.FireappTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.InputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FireappTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

enum class CellType {
    EMPTY, BARRIER, FIRE, FIREFIGHTER
}

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showSimulation by remember { mutableStateOf(false) }

    if (showSimulation) {
        FireSimulationScreen(onBack = { showSimulation = false })
    } else {
        // Main menu screen
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MAPD721 Assignment 3",
                fontSize = 24.sp,
                modifier = Modifier.padding(bottom = 32.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Button(
                    onClick = {
                        showSimulation = true
                    },
                    modifier = Modifier.fillMaxWidth(0.8f)
                ) {
                    Text(text = "Fire Fighter Simulation", fontSize = 18.sp)
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Text(
                    text = "Student ID: 301520576",
                    fontSize = 16.sp
                )
                Text(
                    text = "Patrick Yung",
                    fontSize = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FireSimulationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var grid by remember { mutableStateOf(Array(10) { Array(10) { CellType.EMPTY } }) }
    var currentMode by remember { mutableStateOf(CellType.BARRIER) }
    var generation by remember { mutableStateOf(0) }
    var isSimulating by remember { mutableStateOf(false) }
    var simulationComplete by remember { mutableStateOf(false) }
    var simulationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var backgroundBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showBackgroundImage by remember { mutableStateOf(true) }

    // AI Model Integration
    val aiModel = remember { AIFirefighterModel(context) }
    var useAI by remember { mutableStateOf(true) }
    var aiConfidence by remember { mutableStateOf(aiModel.getConfidence()) }
    var trainingCount by remember { mutableStateOf(aiModel.getTrainingCount()) }

    // Function to refresh AI stats
    fun refreshAIStats() {
        aiConfidence = aiModel.getConfidence()
        trainingCount = aiModel.getTrainingCount()
    }

    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(it)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                backgroundBitmap = bitmap
                inputStream?.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Colors for different cell types (semi-transparent to show background)
    val cellColors = mapOf(
        CellType.EMPTY to Color(0x88FFFFFF),
        CellType.BARRIER to Color(0xCC808080),
        CellType.FIRE to Color(0xCCFF4444),
        CellType.FIREFIGHTER to Color(0xCC4CAF50)
    )

    val cellText = mapOf(
        CellType.EMPTY to "",
        CellType.BARRIER to "O",
        CellType.FIRE to "X",
        CellType.FIREFIGHTER to "F"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fire Fighter Simulation") },
                navigationIcon = {
                    IconButton(onClick = {
                        simulationJob?.cancel()
                        isSimulating = false
                        aiModel.close()
                        onBack()
                    }) {
                        Text("←", fontSize = 24.sp)
                    }
                },
                actions = {
                    // Clear Training Button
                    IconButton(onClick = {
                        aiModel.clearTrainingData()
                        refreshAIStats()
                        android.widget.Toast.makeText(
                            context,
                            "🗑️ AI Memory Cleared!",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }) {
                        Text("🗑️", fontSize = 16.sp)
                    }
                    // AI Toggle Button
                    IconButton(onClick = {
                        useAI = !useAI
                        refreshAIStats()
                    }) {
                        Text(if (useAI) "🤖" else "⚙️", fontSize = 20.sp)
                    }
                    // Upload image button
                    IconButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                        Text("📷", fontSize = 20.sp)
                    }
                    // Toggle background image visibility
                    IconButton(onClick = { showBackgroundImage = !showBackgroundImage }) {
                        Text(if (showBackgroundImage) "🖼" else "🎨", fontSize = 20.sp)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Generation counter and status
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (simulationComplete)
                        Color(0xFF4CAF50) else MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Generation: $generation",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (simulationComplete) {
                        Text(
                            text = "✓ Simulation Complete - Fire Cannot Spread",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (backgroundBitmap != null && showBackgroundImage) {
                        Text(
                            text = "✓ Custom Background Active",
                            fontSize = 12.sp,
                            color = Color(0xFF4CAF50),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    // AI Status Indicator with Training Stats
                    if (useAI) {
                        Text(
                            text = "🤖 AI Mode Active | 🎓 Trained: $trainingCount examples | 🧠 Confidence: ${String.format("%.0f", aiConfidence * 100)}%",
                            fontSize = 10.sp,
                            color = Color(0xFF2196F3),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Text(
                            text = "⚙️ Rule-Based Mode Active",
                            fontSize = 10.sp,
                            color = Color(0xFF9E9E9E),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // Grid container with background image - Fixed aspect ratio to prevent overflow
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .aspectRatio(1f) // This ensures the grid is square and doesn't overflow
            ) {
                // Background image for the entire grid
                if (showBackgroundImage && backgroundBitmap != null) {
                    Image(
                        bitmap = backgroundBitmap!!.asImageBitmap(),
                        contentDescription = "Grid Background",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else if (showBackgroundImage) {
                    // Default gradient background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFE8F5E9), Color(0xFFC8E6C9))
                                )
                            )
                    )
                } else {
                    // Solid white background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                    )
                }

                // Grid overlay with cells
                LazyVerticalGrid(
                    columns = GridCells.Fixed(10),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    userScrollEnabled = false // Disable scrolling to keep grid contained
                ) {
                    items(100) { index ->
                        val row = index / 10
                        val col = index % 10
                        val cellType = grid[row][col]

                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clickable(enabled = !isSimulating && !simulationComplete) {
                                    // Handle cell click
                                    val newGrid = grid.map { it.copyOf() }.toTypedArray()
                                    when (currentMode) {
                                        CellType.BARRIER -> {
                                            newGrid[row][col] = if (newGrid[row][col] == CellType.BARRIER)
                                                CellType.EMPTY else CellType.BARRIER
                                        }
                                        CellType.FIRE -> {
                                            newGrid[row][col] = if (newGrid[row][col] == CellType.FIRE)
                                                CellType.EMPTY else CellType.FIRE
                                        }
                                        else -> {}
                                    }
                                    grid = newGrid
                                    if (simulationComplete) {
                                        simulationComplete = false
                                    }
                                }
                        ) {
                            // Colored overlay based on cell type (semi-transparent to show background through)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(cellColors[cellType] ?: Color.Transparent)
                            )

                            // Text overlay
                            Text(
                                text = cellText[cellType] ?: "",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (cellType) {
                                    CellType.EMPTY -> Color.Black
                                    else -> Color.White
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }

            // Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        currentMode = CellType.BARRIER
                        if (simulationComplete) {
                            simulationComplete = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !isSimulating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentMode == CellType.BARRIER)
                            Color(0xFFFFA500) else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("O", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        currentMode = CellType.FIRE
                        if (simulationComplete) {
                            simulationComplete = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !isSimulating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentMode == CellType.FIRE)
                            Color(0xFFFFA500) else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("X", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        if (!isSimulating && !simulationComplete) {
                            // Start simulation
                            isSimulating = true
                            simulationComplete = false

                            simulationJob = scope.launch {
                                while (true) {
                                    if (!canFireSpread(grid)) {
                                        isSimulating = false
                                        simulationComplete = true
                                        break
                                    }

                                    val nextGrid = simulateStep(grid, useAI, aiModel)

                                    if (gridsEqual(grid, nextGrid)) {
                                        isSimulating = false
                                        simulationComplete = true
                                        break
                                    }

                                    grid = nextGrid
                                    generation++

                                    delay(500)
                                }

                                // Train AI when simulation completes successfully
                                if (simulationComplete && useAI) {
                                    val successfulPlacements = mutableListOf<Pair<Int, Int>>()
                                    for (i in 0 until 10) {
                                        for (j in 0 until 10) {
                                            if (grid[i][j] == CellType.FIREFIGHTER) {
                                                successfulPlacements.add(Pair(i, j))
                                            }
                                        }
                                    }

                                    if (successfulPlacements.isNotEmpty()) {
                                        val initialGridCopy = grid.map { it.copyOf() }.toTypedArray()
                                        aiModel.trainWithResult(initialGridCopy, successfulPlacements)
                                        refreshAIStats()

                                        // Show toast notification
                                        android.widget.Toast.makeText(
                                            context,
                                            "🎓 AI Learned from this simulation!",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        } else if (isSimulating) {
                            simulationJob?.cancel()
                            isSimulating = false
                        } else if (simulationComplete) {
                            grid = Array(10) { Array(10) { CellType.EMPTY } }
                            generation = 0
                            simulationComplete = false
                            currentMode = CellType.BARRIER
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            isSimulating -> Color(0xFFFF6B6B)
                            simulationComplete -> Color(0xFF4CAF50)
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                ) {
                    Text(
                        when {
                            isSimulating -> "⏹"
                            simulationComplete -> "↺"
                            else -> "▶"
                        },
                        fontSize = 20.sp
                    )
                }
            }

            // Image upload instruction
            if (backgroundBitmap == null) {
                Text(
                    text = "📷 Tap camera icon to upload custom background image",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// Check if fire can spread to any empty cell
fun canFireSpread(grid: Array<Array<CellType>>): Boolean {
    for (i in 0 until 10) {
        for (j in 0 until 10) {
            if (grid[i][j] == CellType.FIRE) {
                val directions = arrayOf(
                    Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1)
                )

                for ((dr, dc) in directions) {
                    val newRow = i + dr
                    val newCol = j + dc

                    if (newRow in 0..9 && newCol in 0..9) {
                        if (grid[newRow][newCol] == CellType.EMPTY) {
                            return true
                        }
                    }
                }
            }
        }
    }
    return false
}

// Simulation functions with AI integration
fun simulateStep(currentGrid: Array<Array<CellType>>, useAI: Boolean, aiModel: AIFirefighterModel): Array<Array<CellType>> {
    val newGrid = Array(10) { i -> Array(10) { j -> currentGrid[i][j] } }

    val firePositions = mutableListOf<Pair<Int, Int>>()
    for (i in 0 until 10) {
        for (j in 0 until 10) {
            if (currentGrid[i][j] == CellType.FIRE) {
                firePositions.add(Pair(i, j))
            }
        }
    }

    for ((row, col) in firePositions) {
        spreadFireFromCell(newGrid, row, col)
    }

    val firefightersToPlace = (1..2).random()
    repeat(firefightersToPlace) {
        if (useAI && aiModel.isModelLoaded()) {
            placeFirefighterWithAI(newGrid, aiModel)
        } else {
            placeFirefighter(newGrid)
        }
    }

    return newGrid
}

fun placeFirefighterWithAI(grid: Array<Array<CellType>>, aiModel: AIFirefighterModel) {
    val bestPlacement = aiModel.predictBestPlacement(grid)

    if (bestPlacement != null) {
        val (row, col) = bestPlacement
        if (grid[row][col] == CellType.EMPTY) {
            grid[row][col] = CellType.FIREFIGHTER
        } else {
            // Fallback if AI picks a non-empty cell
            placeFirefighter(grid)
        }
    } else {
        // Fallback to rule-based placement if AI fails
        placeFirefighter(grid)
    }
}

fun spreadFireFromCell(grid: Array<Array<CellType>>, row: Int, col: Int) {
    val directions = arrayOf(
        Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1)
    )

    for ((dr, dc) in directions) {
        val newRow = row + dr
        val newCol = col + dc

        if (newRow in 0..9 && newCol in 0..9) {
            if (grid[newRow][newCol] == CellType.EMPTY) {
                grid[newRow][newCol] = CellType.FIRE
            }
        }
    }
}

fun placeFirefighter(grid: Array<Array<CellType>>) {
    val firePositions = mutableListOf<Pair<Int, Int>>()
    val emptyCells = mutableListOf<Pair<Int, Int>>()

    for (i in 0 until 10) {
        for (j in 0 until 10) {
            when (grid[i][j]) {
                CellType.FIRE -> firePositions.add(Pair(i, j))
                CellType.EMPTY -> emptyCells.add(Pair(i, j))
                else -> {}
            }
        }
    }

    if (emptyCells.isEmpty()) return

    val adjacentToFire = mutableListOf<Pair<Int, Int>>()
    val directions = arrayOf(Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1))

    for ((fireRow, fireCol) in firePositions) {
        for ((dr, dc) in directions) {
            val adjRow = fireRow + dr
            val adjCol = fireCol + dc
            val pos = Pair(adjRow, adjCol)

            if (adjRow in 0..9 && adjCol in 0..9 &&
                grid[adjRow][adjCol] == CellType.EMPTY &&
                !adjacentToFire.contains(pos)) {
                adjacentToFire.add(pos)
            }
        }
    }

    val placementPosition = if (adjacentToFire.isNotEmpty() && kotlin.random.Random.nextDouble() < 0.7) {
        adjacentToFire.random()
    } else {
        emptyCells.random()
    }

    val (row, col) = placementPosition
    grid[row][col] = CellType.FIREFIGHTER
}

fun gridsEqual(grid1: Array<Array<CellType>>, grid2: Array<Array<CellType>>): Boolean {
    for (i in 0 until 10) {
        for (j in 0 until 10) {
            if (grid1[i][j] != grid2[i][j]) {
                return false
            }
        }
    }
    return true
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    FireappTheme {
        MainScreen()
    }
}