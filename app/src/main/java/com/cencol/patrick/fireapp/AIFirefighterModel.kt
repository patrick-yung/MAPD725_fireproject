package com.cencol.patrick.fireapp

import android.content.Context
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.random.Random

class AIFirefighterModel(context: Context) {

    private var interpreter: org.tensorflow.lite.Interpreter? = null
    private var modelLoaded = false
    private val context = context

    // File paths for saving trained data
    private val weightsFile = File(context.filesDir, "ai_weights.dat")
    private val biasFile = File(context.filesDir, "ai_bias.dat")
    private val trainingDataFile = File(context.filesDir, "ai_training_data.dat")
    private val confidenceFile = File(context.filesDir, "ai_confidence.dat")

    // Store training data: grid patterns and successful placements
    private data class TrainingExample(
        val gridState: String,
        val successfulPlacements: List<Pair<Int, Int>>
    ) : java.io.Serializable

    private val trainingData = mutableListOf<TrainingExample>()

    // Simple neural network simulation (weights matrix)
    private var weights = Array(100) { FloatArray(100) { Random.nextFloat() } }
    private var bias = Array(100) { Random.nextFloat() }

    // Track training statistics
    private var totalTrainingExamples = 0
    private var aiConfidence = 0.7f // Start with 70% confidence

    init {
        loadModel(context)
        loadSavedData() // Load previously trained data
    }

    private fun loadModel(context: Context) {
        try {
            // For now, we'll use our simulated AI
            modelLoaded = true
            println("🤖 AI Model initialized (simulated)")
        } catch (e: Exception) {
            e.printStackTrace()
            modelLoaded = false
        }
    }

    private fun loadSavedData() {
        // Load weights
        try {
            if (weightsFile.exists()) {
                ObjectInputStream(weightsFile.inputStream()).use { inp ->
                    @Suppress("UNCHECKED_CAST")
                    weights = inp.readObject() as Array<FloatArray>
                }
                println("✅ Loaded AI weights from previous training")
            }
        } catch (e: Exception) {
            println("⚠️ Could not load weights: ${e.message}")
        }

        // Load bias
        try {
            if (biasFile.exists()) {
                ObjectInputStream(biasFile.inputStream()).use { inp ->
                    @Suppress("UNCHECKED_CAST")
                    bias = inp.readObject() as Array<Float>
                }
                println("✅ Loaded AI bias from previous training")
            }
        } catch (e: Exception) {
            println("⚠️ Could not load bias: ${e.message}")
        }

        // Load training data
        try {
            if (trainingDataFile.exists()) {
                ObjectInputStream(trainingDataFile.inputStream()).use { inp ->
                    @Suppress("UNCHECKED_CAST")
                    val loadedData = inp.readObject() as List<TrainingExample>
                    trainingData.addAll(loadedData)
                    totalTrainingExamples = trainingData.size
                }
                println("✅ Loaded ${totalTrainingExamples} training examples from memory")
            }
        } catch (e: Exception) {
            println("⚠️ Could not load training data: ${e.message}")
        }

        // Load confidence
        try {
            if (confidenceFile.exists()) {
                ObjectInputStream(confidenceFile.inputStream()).use { inp ->
                    aiConfidence = inp.readObject() as Float
                }
                println("✅ Loaded AI confidence: ${(aiConfidence * 100).toInt()}%")
            }
        } catch (e: Exception) {
            println("⚠️ Could not load confidence: ${e.message}")
        }
    }

    fun saveAllData() {
        try {
            // Save weights
            ObjectOutputStream(weightsFile.outputStream()).use { out ->
                out.writeObject(weights)
            }

            // Save bias
            ObjectOutputStream(biasFile.outputStream()).use { out ->
                out.writeObject(bias)
            }

            // Save training data
            ObjectOutputStream(trainingDataFile.outputStream()).use { out ->
                out.writeObject(trainingData.toList())
            }

            // Save confidence
            ObjectOutputStream(confidenceFile.outputStream()).use { out ->
                out.writeObject(aiConfidence)
            }

            println("✅ AI data saved successfully!")
            println("   - $totalTrainingExamples training examples")
            println("   - Confidence: ${(aiConfidence * 100).toInt()}%")
        } catch (e: Exception) {
            println("❌ Failed to save AI data: ${e.message}")
        }
    }

    fun clearTrainingData() {
        trainingData.clear()
        totalTrainingExamples = 0
        aiConfidence = 0.7f

        // Reset weights to random
        weights = Array(100) { FloatArray(100) { Random.nextFloat() } }
        bias = Array(100) { Random.nextFloat() }

        // Delete saved files
        weightsFile.delete()
        biasFile.delete()
        trainingDataFile.delete()
        confidenceFile.delete()

        println("🗑️ All training data cleared!")
    }

    fun getTrainingStats(): Triple<Int, Float, Int> {
        return Triple(totalTrainingExamples, aiConfidence, trainingData.size)
    }

    // AI inference: predict best firefighter placement
    fun predictBestPlacement(grid: Array<Array<CellType>>): Pair<Int, Int>? {
        if (!modelLoaded) return null

        // Find all empty cells
        val emptyCells = mutableListOf<Pair<Int, Int>>()
        for (i in 0 until 10) {
            for (j in 0 until 10) {
                if (grid[i][j] == CellType.EMPTY) {
                    emptyCells.add(Pair(i, j))
                }
            }
        }

        if (emptyCells.isEmpty()) return null

        // Check if we have similar past successful placements
        val currentState = gridToString(grid)
        val similarExamples = trainingData.filter {
            it.gridState == currentState || areSimilarGrids(it.gridState, currentState)
        }

        val scores = mutableMapOf<Pair<Int, Int>, Float>()

        for ((row, col) in emptyCells) {
            var score = 0.0f

            // Factor 1: Learn from past successful placements
            var pastPlacementBonus = 0.0f
            if (similarExamples.isNotEmpty()) {
                for (example in similarExamples) {
                    if (example.successfulPlacements.contains(Pair(row, col))) {
                        pastPlacementBonus += 15.0f
                    }
                }
                pastPlacementBonus = pastPlacementBonus / similarExamples.size.toFloat()
            }
            score += pastPlacementBonus

            // Factor 2: Adjacent to fire (higher score)
            score += countAdjacentFire(grid, row, col) * 10.0f

            // Factor 3: Blocks potential spread paths
            score += countSpreadPaths(grid, row, col) * 5.0f

            // Factor 4: Strategic position (center vs edges)
            score += calculateStrategicValue(row, col) * 3.0f

            // Factor 5: Proximity to existing firefighters
            score += calculateProximityToFirefighters(grid, row, col) * 2.0f

            // Factor 6: Protect high-value areas
            score += calculateProtectionValue(grid, row, col) * 4.0f

            // Factor 7: Weighted by AI confidence
            score *= (0.5f + aiConfidence * 0.5f)

            scores[Pair(row, col)] = score
        }

        // Return the highest scoring cell
        return scores.maxByOrNull { it.value }?.key
    }

    private fun areSimilarGrids(grid1: String, grid2: String): Boolean {
        // Check if grids are similar (80% match)
        if (grid1.length != grid2.length) return false
        var matches = 0
        for (i in grid1.indices) {
            if (grid1[i] == grid2[i]) matches++
        }
        return matches.toFloat() / grid1.length > 0.8f
    }

    // Train the AI with successful simulation results
    fun trainWithResult(initialGrid: Array<Array<CellType>>, successfulPlacements: List<Pair<Int, Int>>) {
        val gridState = gridToString(initialGrid)

        // Avoid duplicate training data
        if (!trainingData.any { it.gridState == gridState }) {
            trainingData.add(TrainingExample(gridState, successfulPlacements))
            totalTrainingExamples++
        }

        // Update weights based on training data
        updateWeights(initialGrid, successfulPlacements)

        // Increase confidence based on training
        aiConfidence = minOf(0.95f, aiConfidence + 0.02f)

        // Save after each training session
        saveAllData()

        println("🤖 AI trained! Total examples: $totalTrainingExamples | Confidence: ${(aiConfidence * 100).toInt()}%")
    }

    private fun updateWeights(grid: Array<Array<CellType>>, successfulPlacements: List<Pair<Int, Int>>) {
        for ((row, col) in successfulPlacements) {
            val index = row * 10 + col

            // Increase weights for successful placements
            for (i in 0 until 100) {
                weights[i][index] += 0.01f
            }
            bias[index] += 0.01f

            // Also strengthen weights for similar grid patterns
            val currentState = gridToString(grid)
            val similarExamples = trainingData.filter {
                it.gridState != currentState && areSimilarGrids(it.gridState, currentState)
            }

            for (example in similarExamples) {
                for ((exRow, exCol) in example.successfulPlacements) {
                    val exIndex = exRow * 10 + exCol
                    weights[exIndex][index] += 0.005f
                }
            }
        }
    }

    // Helper functions for scoring
    private fun countAdjacentFire(grid: Array<Array<CellType>>, row: Int, col: Int): Int {
        var count = 0
        val directions = arrayOf(
            Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1)
        )

        for ((dr, dc) in directions) {
            val newRow = row + dr
            val newCol = col + dc
            if (newRow in 0..9 && newCol in 0..9) {
                if (grid[newRow][newCol] == CellType.FIRE) {
                    count++
                }
            }
        }
        return count
    }

    private fun countSpreadPaths(grid: Array<Array<CellType>>, row: Int, col: Int): Int {
        var count = 0
        val directions = arrayOf(
            Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1)
        )

        for ((dr, dc) in directions) {
            val newRow = row + dr
            val newCol = col + dc
            if (newRow in 0..9 && newCol in 0..9) {
                if (grid[newRow][newCol] == CellType.EMPTY) {
                    if (countAdjacentFire(grid, newRow, newCol) > 0) {
                        count++
                    }
                }
            }
        }
        return count
    }

    private fun calculateStrategicValue(row: Int, col: Int): Float {
        val centerRow = 4.5
        val centerCol = 4.5
        val distance = Math.sqrt(Math.pow(row - centerRow, 2.0) + Math.pow(col - centerCol, 2.0))
        return (10.0f - distance.toFloat()) / 10.0f
    }

    private fun calculateProximityToFirefighters(grid: Array<Array<CellType>>, row: Int, col: Int): Float {
        var minDistance = Float.MAX_VALUE

        for (i in 0 until 10) {
            for (j in 0 until 10) {
                if (grid[i][j] == CellType.FIREFIGHTER) {
                    val distance = Math.sqrt(Math.pow(row.toDouble() - i, 2.0) + Math.pow(col.toDouble() - j, 2.0))
                    minDistance = minOf(minDistance, distance.toFloat())
                }
            }
        }

        return if (minDistance == Float.MAX_VALUE) 0.0f else 1.0f / minDistance
    }

    private fun calculateProtectionValue(grid: Array<Array<CellType>>, row: Int, col: Int): Float {
        var value = 0.0f

        for (i in 0 until 10) {
            for (j in 0 until 10) {
                if (grid[i][j] == CellType.EMPTY) {
                    val paths = countSpreadPaths(grid, i, j)
                    val distance = Math.sqrt(Math.pow(row.toDouble() - i, 2.0) + Math.pow(col.toDouble() - j, 2.0))
                    value += paths.toFloat() / (distance.toFloat() + 1.0f)
                }
            }
        }

        return value
    }

    private fun gridToString(grid: Array<Array<CellType>>): String {
        val builder = StringBuilder()
        for (i in 0 until 10) {
            for (j in 0 until 10) {
                builder.append(when (grid[i][j]) {
                    CellType.EMPTY -> "0"
                    CellType.BARRIER -> "1"
                    CellType.FIRE -> "2"
                    CellType.FIREFIGHTER -> "3"
                })
            }
        }
        return builder.toString()
    }

    fun close() {
        saveAllData() // Save before closing
        interpreter?.close()
    }

    fun isModelLoaded(): Boolean = modelLoaded
    fun getConfidence(): Float = aiConfidence
    fun getTrainingCount(): Int = totalTrainingExamples
}