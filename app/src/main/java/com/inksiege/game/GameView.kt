package com.inksiege.game

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.sqrt
import kotlin.random.Random

class GameView(context: Context) : SurfaceView(context), Runnable {

    // --- Sound System ---
    init {
        SynthAudio.init()
    }

    // --- Threading ---
    private var gameThread: Thread? = null
    @Volatile private var isRunning = false
    private val targetFPS = 60
    private val targetFrameTime = 1000L / targetFPS

    // --- Game States ---
    enum class State { MENU, PLAYING, GAME_OVER }
    private var currentState = State.MENU
    private var menuBlinkTimer = 0f

    // --- Screen Shake ---
    private var shakeMagnitude = 0f
    private var shakeDuration = 0f

    // --- Drawing & Paints ---
    private val bgPaint = Paint().apply { color = Color.BLACK }
    
    // Normal Ink (Cyan)
    private val inkPaint = Paint().apply {
        color = Color.rgb(0, 240, 255)
        strokeWidth = 8f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    
    // Explosive Ink (Magenta)
    private val explosiveInkPaint = Paint(inkPaint).apply {
        color = Color.rgb(255, 0, 255)
    }

    private val uiPaint = Paint().apply {
        color = Color.WHITE
        textSize = 56f
        isAntiAlias = true
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val subUiPaint = Paint(uiPaint).apply { textSize = 36f; color = Color.LTGRAY }

    // --- Game State Variables ---
    private val inkBarriers = mutableListOf<Barrier>()
    private val enemies = mutableListOf<Enemy>()
    private val particles = mutableListOf<Particle>()
    private val shockwaves = mutableListOf<Shockwave>()
    private val powerUps = mutableListOf<PowerUp>()
    private var currentStroke = mutableListOf<PointF>()
    private var score = 0
    private var wave = 1
    private var lives = 10
    private var isUsingStylus = false
    private var isExplosiveMode = false
    private var spawnTimer = 0f
    private var powerUpSpawnTimer = 0f
    
    // --- Active Power-up Effects ---
    private var timeFreezeActive = false
    private var timeFreezeTimer = 0f
    private var inkBoostActive = false
    private var inkBoostTimer = 0f

    // --- INK SYSTEM ---
    private val maxInk = 1000f
    private var currentInk = maxInk
    private val inkRegenPerFrame = 2.5f
    private val inkCostPerPixel = 0.4f
    private var lastDrawPoint: PointF? = null

    // --- Screen dimensions ---
    private var screenW = 0f
    private var screenH = 0f

    // ====================================================
    //  DATA CLASSES
    // ====================================================
    data class Barrier(
        val points: List<PointF>,
        val paint: Paint,
        var health: Float = 100f,
        val isExplosive: Boolean = false
    ) {
        val centerX: Float get() = points.map { it.x }.average().toFloat()
        val centerY: Float get() = points.map { it.y }.average().toFloat()
    }

    enum class EnemyType { SCOUT, BRUTE, SPLITTER }

    data class Enemy(
        var x: Float,
        var y: Float,
        var speed: Float,
        var radius: Float,
        var health: Float,
        val maxHealth: Float,
        val type: EnemyType,
        val color: Int
    )

    data class Particle(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var life: Float, val maxLife: Float,
        val color: Int, val size: Float
    )

    data class Shockwave(
        var x: Float, var y: Float,
        var radius: Float, val maxRadius: Float,
        var life: Float, val maxLife: Float,
        val color: Int
    )
    
    enum class PowerUpType { TIME_FREEZE, INK_BOOST, FULL_HEAL }
    
    data class PowerUp(
        var x: Float, var y: Float,
        var vy: Float,
        val type: PowerUpType,
        val color: Int,
        var life: Float = 600f // 10 seconds at 60fps
    )

    // ====================================================
    //  LIFECYCLE
    // ====================================================
    fun resume() {
        isRunning = true
        gameThread = Thread(this).also { it.start() }
    }

    fun pause() {
        isRunning = false
        try { gameThread?.join(500) } catch (_: InterruptedException) {}
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        screenW = w.toFloat()
        screenH = h.toFloat()
    }

    // ====================================================
    //  GAME LOOP
    // ====================================================
    override fun run() {
        while (isRunning) {
            val startTime = System.currentTimeMillis()
            update()
            draw()
            val elapsed = System.currentTimeMillis() - startTime
            val sleepTime = targetFrameTime - elapsed
            if (sleepTime > 0) try { Thread.sleep(sleepTime) } catch (_: InterruptedException) {}
        }
    }

    // ====================================================
    //  UPDATE
    // ====================================================
    private fun update() {
        menuBlinkTimer += 0.05f
        if (currentState != State.PLAYING) return

        // --- INK REGEN ---
        val regenRate = if (inkBoostActive) inkRegenPerFrame * 3f else inkRegenPerFrame
        if (currentInk < maxInk) {
            currentInk += regenRate
            if (currentInk > maxInk) currentInk = maxInk
        }

        // --- SCREEN SHAKE DECAY ---
        if (shakeDuration > 0) {
            shakeDuration -= (1f / targetFPS)
            if (shakeDuration <= 0) shakeMagnitude = 0f
        }

        // --- SPAWN ENEMIES ---
        if (!timeFreezeActive) {
            spawnTimer -= (1f / targetFPS)
            if (spawnTimer <= 0) {
                spawnEnemy()
                spawnTimer = (2.5f - (wave * 0.1f)).coerceAtLeast(0.5f)
            }
        }

        // --- UPDATE ENEMIES & COLLISIONS ---
        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val enemy = iterator.next()
            
            // Freeze enemies if time freeze is active
            if (!timeFreezeActive) {
                enemy.x -= enemy.speed
            }

            var hitBarrier = false
            for (barrier in inkBarriers) {
                for (point in barrier.points) {
                    val dist = sqrt((enemy.x - point.x).pow(2) + (enemy.y - point.y).pow(2))
                    if (dist < enemy.radius + barrier.paint.strokeWidth) {
                        
                        if (barrier.isExplosive) {
                            triggerExplosion(barrier.centerX, barrier.centerY)
                            inkBarriers.remove(barrier)
                            hitBarrier = true
                            break
                        } else {
                            enemy.health -= 1.0f
                            barrier.health -= 0.5f
                            hitBarrier = true
                            break
                        }
                    }
                }
                if (hitBarrier) break
            }

            if (enemy.health <= 0) {
                score += when (enemy.type) {
                    EnemyType.SCOUT -> 10
                    EnemyType.BRUTE -> 30
                    EnemyType.SPLITTER -> 20
                }
                spawnDeathParticles(enemy.x, enemy.y, enemy.color, enemy.radius.toInt())
                SynthAudio.playHit()
                
                if (enemy.type == EnemyType.SPLITTER) {
                    enemies.add(createEnemy(EnemyType.SCOUT, enemy.x, enemy.y - 20f))
                    enemies.add(createEnemy(EnemyType.SCOUT, enemy.x, enemy.y + 20f))
                }
                iterator.remove()
                continue
            }

            if (enemy.x <= 40f) {
                lives--
                triggerScreenShake(15f, 0.5f)
                SynthAudio.playHit()
                iterator.remove()
                if (lives <= 0) currentState = State.GAME_OVER
            }
        }

        inkBarriers.removeAll { it.health <= 0 }

        particles.iterator().let {
            while (it.hasNext()) {
                val p = it.next()
                p.x += p.vx; p.y += p.vy; p.vy += 0.2f; p.life -= 1f
                if (p.life <= 0) it.remove()
            }
        }

        shockwaves.iterator().let {
            while (it.hasNext()) {
                val s = it.next()
                s.radius += 10f
                s.life -= 1f
                if (s.life <= 0) it.remove()
            }
        }

        // --- SPAWN POWER-UPS ---
        powerUpSpawnTimer -= (1f / targetFPS)
        if (powerUpSpawnTimer <= 0 && Random.nextFloat() < 0.3f) {
            spawnPowerUp()
            powerUpSpawnTimer = Random.nextFloat() * 10f + 10f // 10-20 seconds
        }

        // --- UPDATE POWER-UPS ---
        powerUps.iterator().let {
            while (it.hasNext()) {
                val p = it.next()
                p.y += p.vy
                p.vy += 0.15f // gravity
                p.life -= 1f
                if (p.life <= 0 || p.y > screenH) {
                    it.remove()
                    continue
                }
                
                // Check collision with player's ink barriers
                for (barrier in inkBarriers) {
                    for (point in barrier.points) {
                        val dist = sqrt((p.x - point.x).pow(2) + (p.y - point.y).pow(2))
                        if (dist < 30f + barrier.paint.strokeWidth) {
                            activatePowerUp(p.type)
                            it.remove()
                            break
                        }
                    }
                    if (!powerUps.contains(p)) break
                }
            }
        }

        // --- UPDATE ACTIVE POWER-UP EFFECTS ---
        if (timeFreezeActive) {
            timeFreezeTimer -= (1f / targetFPS)
            if (timeFreezeTimer <= 0) timeFreezeActive = false
        }
        
        if (inkBoostActive) {
            inkBoostTimer -= (1f / targetFPS)
            if (inkBoostTimer <= 0) inkBoostActive = false
        }

        wave = 1 + (score / 150)
    }

    private fun triggerExplosion(x: Float, y: Float) {
        val explosionRadius = 200f
        val damage = 60f
        
        shockwaves.add(Shockwave(x, y, 0f, explosionRadius, 30f, 30f, Color.rgb(255, 100, 255)))
        
        for (i in 0 until 40) {
            val angle = Random.nextDouble() * Math.PI * 2
            val speed = Random.nextFloat() * 10f + 5f
            particles.add(Particle(
                x, y,
                (Math.cos(angle) * speed).toFloat(),
                (Math.sin(angle) * speed).toFloat(),
                50f, 50f, Color.rgb(255, 0, 255), Random.nextFloat() * 8f + 4f
            ))
        }

        for (enemy in enemies) {
            val dist = sqrt((enemy.x - x).pow(2) + (enemy.y - y).pow(2))
            if (dist < explosionRadius) {
                enemy.health -= damage
            }
        }

        triggerScreenShake(20f, 0.4f)
        SynthAudio.playExplosion()
    }

    private fun spawnEnemy() {
        val type = when {
            wave < 3 -> EnemyType.SCOUT
            wave < 6 -> if (Random.nextFloat() < 0.7f) EnemyType.SCOUT else EnemyType.SPLITTER
            else -> {
                val roll = Random.nextFloat()
                when {
                    roll < 0.5f -> EnemyType.SCOUT
                    roll < 0.8f -> EnemyType.SPLITTER
                    else -> EnemyType.BRUTE
                }
            }
        }
        enemies.add(createEnemy(type, screenW + 50f, Random.nextFloat() * (screenH - 200f) + 100f))
    }
    
    private fun spawnPowerUp() {
        val type = when (Random.nextInt(3)) {
            0 -> PowerUpType.TIME_FREEZE
            1 -> PowerUpType.INK_BOOST
            else -> PowerUpType.FULL_HEAL
        }
        
        val color = when (type) {
            PowerUpType.TIME_FREEZE -> Color.rgb(0, 200, 255)
            PowerUpType.INK_BOOST -> Color.rgb(0, 255, 150)
            PowerUpType.FULL_HEAL -> Color.rgb(255, 100, 100)
        }
        
        powerUps.add(PowerUp(
            x = Random.nextFloat() * (screenW - 200f) + 100f,
            y = -50f,
            vy = 2f,
            type = type,
            color = color
        ))
    }
    
    private fun activatePowerUp(type: PowerUpType) {
        score += 50 // Bonus points for collecting
        
        when (type) {
            PowerUpType.TIME_FREEZE -> {
                timeFreezeActive = true
                timeFreezeTimer = 5f // 5 seconds
                triggerScreenShake(10f, 0.3f)
                SynthAudio.playPowerUp()
                // Spawn visual effect
                for (i in 0 until 50) {
                    val angle = Random.nextDouble() * Math.PI * 2
                    val speed = Random.nextFloat() * 8f + 4f
                    particles.add(Particle(
                        screenW / 2, screenH / 2,
                        (Math.cos(angle) * speed).toFloat(),
                        (Math.sin(angle) * speed).toFloat(),
                        90f, 90f, Color.rgb(0, 200, 255), Random.nextFloat() * 8f + 4f
                    ))
                }
            }
            PowerUpType.INK_BOOST -> {
                inkBoostActive = true
                inkBoostTimer = 8f // 8 seconds
                currentInk = maxInk // Instant refill
                SynthAudio.playPowerUp()
                // Spawn visual effect
                for (i in 0 until 50) {
                    val angle = Random.nextDouble() * Math.PI * 2
                    val speed = Random.nextFloat() * 8f + 4f
                    particles.add(Particle(
                        screenW / 2, screenH / 2,
                        (Math.cos(angle) * speed).toFloat(),
                        (Math.sin(angle) * speed).toFloat(),
                        90f, 90f, Color.rgb(0, 255, 150), Random.nextFloat() * 8f + 4f
                    ))
                }
            }
            PowerUpType.FULL_HEAL -> {
                lives = (lives + 3).coerceAtMost(10)
                SynthAudio.playPowerUp()
                // Spawn visual effect
                for (i in 0 until 50) {
                    val angle = Random.nextDouble() * Math.PI * 2
                    val speed = Random.nextFloat() * 8f + 4f
                    particles.add(Particle(
                        screenW / 2, screenH / 2,
                        (Math.cos(angle) * speed).toFloat(),
                        (Math.sin(angle) * speed).toFloat(),
                        90f, 90f, Color.rgb(255, 100, 100), Random.nextFloat() * 8f + 4f
                    ))
                }
            }
        }
    }

    private fun createEnemy(type: EnemyType, x: Float, y: Float): Enemy {
        return when (type) {
            EnemyType.SCOUT -> Enemy(x, y, 3.5f, 15f, 20f, 20f, type, Color.rgb(255, 100, 100))
            EnemyType.BRUTE -> Enemy(x, y, 1.0f, 40f, 150f, 150f, type, Color.rgb(150, 50, 255))
            EnemyType.SPLITTER -> Enemy(x, y, 2.0f, 25f, 60f, 60f, type, Color.rgb(255, 200, 0))
        }
    }

    private fun spawnDeathParticles(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            val angle = Random.nextDouble() * Math.PI * 2
            val speed = Random.nextFloat() * 5f + 2f
            particles.add(Particle(
                x, y,
                (Math.cos(angle) * speed).toFloat(),
                (Math.sin(angle) * speed).toFloat(),
                40f, 40f, color, Random.nextFloat() * 6f + 2f
            ))
        }
    }

    private fun spawnInkSplatter(x: Float, y: Float, color: Int) {
        for (i in 0 until 30) {
            val angle = Random.nextDouble() * Math.PI * 2
            val speed = Random.nextFloat() * 8f + 3f
            particles.add(Particle(
                x, y,
                (Math.cos(angle) * speed).toFloat(),
                (Math.sin(angle) * speed).toFloat(),
                60f, 60f, color, Random.nextFloat() * 10f + 4f
            ))
        }
    }

    private fun triggerScreenShake(magnitude: Float, duration: Float) {
        shakeMagnitude = magnitude
        shakeDuration = duration
    }

    // ====================================================
    //  DRAW
    // ====================================================
    private fun draw() {
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawColor(Color.BLACK)

            if (shakeDuration > 0) {
                val dx = Random.nextFloat() * shakeMagnitude * 2 - shakeMagnitude
                val dy = Random.nextFloat() * shakeMagnitude * 2 - shakeMagnitude
                canvas.translate(dx, dy)
            }

            when (currentState) {
                State.MENU -> drawMenu(canvas)
                State.PLAYING -> drawGame(canvas)
                State.GAME_OVER -> drawGameOver(canvas)
            }

        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawMenu(canvas: Canvas) {
        val titlePaint = Paint(uiPaint).apply { textSize = 120f; color = Color.rgb(0, 240, 255) }
        canvas.drawText("INK SIEGE", screenW / 2, screenH / 2 - 100, titlePaint)
        canvas.drawText("Defend the Base", screenW / 2, screenH / 2, subUiPaint)

        val hintPaint = Paint(subUiPaint).apply { textSize = 28f; color = Color.rgb(255, 0, 255) }
        canvas.drawText("Hold S Pen Button for Explosives", screenW / 2, screenH / 2 + 80, hintPaint)

        val alpha = ((Math.sin(menuBlinkTimer.toDouble()) + 1) / 2 * 255).toInt()
        val startPaint = Paint(subUiPaint).apply { this.alpha = alpha }
        canvas.drawText("TAP TO START", screenW / 2, screenH / 2 + 180, startPaint)
    }

    private fun drawGameOver(canvas: Canvas) {
        drawGame(canvas) 
        val overlayPaint = Paint().apply { color = Color.argb(180, 0, 0, 0) }
        canvas.drawRect(0f, 0f, screenW, screenH, overlayPaint)

        val titlePaint = Paint(uiPaint).apply { textSize = 100f; color = Color.rgb(255, 50, 50) }
        canvas.drawText("BASE DESTROYED", screenW / 2, screenH / 2 - 80, titlePaint)
        canvas.drawText("Final Score: $score", screenW / 2, screenH / 2 + 20, uiPaint)

        val alpha = ((Math.sin(menuBlinkTimer.toDouble()) + 1) / 2 * 255).toInt()
        val startPaint = Paint(subUiPaint).apply { this.alpha = alpha }
        canvas.drawText("TAP TO RESTART", screenW / 2, screenH / 2 + 150, startPaint)
    }

    private fun drawGame(canvas: Canvas) {
        val basePaint = Paint().apply {
            color = Color.rgb(0, 255, 150)
            strokeWidth = 8f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(40f, 0f, 40f, screenH, basePaint)

        for (barrier in inkBarriers) {
            val alpha = (barrier.health / 100f * 255).toInt().coerceIn(50, 255)
            barrier.paint.alpha = alpha
            drawSmoothPath(canvas, barrier.points, barrier.paint)
        }

        if (currentStroke.size > 1) {
            drawSmoothPath(canvas, currentStroke, if (isExplosiveMode) explosiveInkPaint else inkPaint)
        }

        for (enemy in enemies) {
            val glowPaint = Paint().apply {
                color = Color.argb(60, Color.red(enemy.color), Color.green(enemy.color), Color.blue(enemy.color))
                isAntiAlias = true
            }
            canvas.drawCircle(enemy.x, enemy.y, enemy.radius * 1.6f, glowPaint)
            canvas.drawCircle(enemy.x, enemy.y, enemy.radius, Paint().apply { color = enemy.color; isAntiAlias = true })

            val barW = enemy.radius * 2
            val healthPct = enemy.health / enemy.maxHealth
            val healthPaint = Paint().apply { color = Color.GREEN }
            canvas.drawRect(
                enemy.x - barW / 2, enemy.y - enemy.radius - 15,
                enemy.x - barW / 2 + barW * healthPct, enemy.y - enemy.radius - 8,
                healthPaint
            )
        }

        for (s in shockwaves) {
            val alpha = (s.life / s.maxLife * 255).toInt()
            val sPaint = Paint().apply {
                color = s.color
                this.alpha = alpha
                style = Paint.Style.STROKE
                strokeWidth = 10f
                isAntiAlias = true
            }
            canvas.drawCircle(s.x, s.y, s.radius, sPaint)
        }

        for (p in particles) {
            val alpha = (p.life / p.maxLife * 255).toInt()
            val pPaint = Paint().apply { 
                color = p.color
                this.alpha = alpha.coerceIn(0, 255)
                isAntiAlias = true
            }
            canvas.drawCircle(p.x, p.y, p.size, pPaint)
        }
        
        // Draw power-ups
        for (pu in powerUps) {
            val glowPaint = Paint().apply {
                color = Color.argb(100, Color.red(pu.color), Color.green(pu.color), Color.blue(pu.color))
                isAntiAlias = true
            }
            canvas.drawCircle(pu.x, pu.y, 35f, glowPaint)
            canvas.drawCircle(pu.x, pu.y, 25f, Paint().apply { 
                color = pu.color
                style = Paint.Style.FILL
                isAntiAlias = true
            })
            
            // Draw icon based on type
            val iconPaint = Paint().apply {
                color = Color.WHITE
                textSize = 24f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val icon = when (pu.type) {
                PowerUpType.TIME_FREEZE -> "❄"
                PowerUpType.INK_BOOST -> "⚡"
                PowerUpType.FULL_HEAL -> "+"
            }
            canvas.drawText(icon, pu.x, pu.y + 8f, iconPaint)
        }

        canvas.drawText("Score: $score", 150f, 70f, uiPaint)
        canvas.drawText("Wave: $wave", screenW / 2, 70f, uiPaint)
        canvas.drawText("Lives: $lives", screenW - 150f, 70f, uiPaint)
        
        // Draw active power-up indicators
        var indicatorY = 120f
        if (timeFreezeActive) {
            val freezePaint = Paint(uiPaint).apply { 
                textSize = 28f
                color = Color.rgb(0, 200, 255)
            }
            canvas.drawText("TIME FREEZE: ${String.format("%.1f", timeFreezeTimer)}s", screenW / 2, indicatorY, freezePaint)
            indicatorY += 40f
        }
        if (inkBoostActive) {
            val boostPaint = Paint(uiPaint).apply { 
                textSize = 28f
                color = Color.rgb(0, 255, 150)
            }
            canvas.drawText("INK BOOST: ${String.format("%.1f", inkBoostTimer)}s", screenW / 2, indicatorY, boostPaint)
        }

        drawInkMeter(canvas)
    }

    private fun drawInkMeter(canvas: Canvas) {
        val meterW = 600f
        val meterH = 24f
        val meterX = (screenW - meterW) / 2
        val meterY = screenH - 60f

        canvas.drawRoundRect(meterX, meterY, meterX + meterW, meterY + meterH, 12f, 12f, Paint().apply { color = Color.rgb(30, 30, 40) })

        val fillPct = currentInk / maxInk
        val fillPaint = Paint().apply { color = if (fillPct > 0.3f) Color.rgb(0, 240, 255) else Color.rgb(255, 50, 50) }
        canvas.drawRoundRect(meterX, meterY, meterX + meterW * fillPct, meterY + meterH, 12f, 12f, fillPaint)

        val borderPaint = Paint().apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f }
        canvas.drawRoundRect(meterX, meterY, meterX + meterW, meterY + meterH, 12f, 12f, borderPaint)

        val inkTextPaint = Paint(subUiPaint).apply { textSize = 24f; textAlign = Paint.Align.RIGHT }
        canvas.drawText("INK", meterX - 20f, meterY + 20f, inkTextPaint)
    }

    private fun drawSmoothPath(canvas: Canvas, points: List<PointF>, paint: Paint) {
        if (points.size < 2) return
        val path = Path()
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
        canvas.drawPath(path, paint)
    }

    // ====================================================
    //  INPUT
    // ====================================================
    override fun onTouchEvent(event: MotionEvent): Boolean {
        isUsingStylus = event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
        
        if (currentState != State.PLAYING) {
            if (event.action == MotionEvent.ACTION_DOWN) {
                if (currentState == State.GAME_OVER) resetGame()
                currentState = State.PLAYING
            }
            return true
        }

        val pressure = event.pressure
        if (isUsingStylus) {
            val buttonState = event.getButtonState(event.getToolType(0))
            isExplosiveMode = (buttonState and MotionEvent.BUTTON_SECONDARY) != 0
        }

        when (event.action) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE -> {
                val x = event.x
                val y = event.y
                
                if (currentStroke.isEmpty()) {
                    currentStroke.add(PointF(x, y))
                    lastDrawPoint = PointF(x, y)
                } else {
                    val last = lastDrawPoint ?: return true
                    val dist = sqrt((x - last.x).pow(2) + (y - last.y).pow(2))
                    val cost = dist * inkCostPerPixel
                    
                    if (currentInk >= cost) {
                        currentStroke.add(PointF(x, y))
                        lastDrawPoint = PointF(x, y)
                        currentInk -= cost
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (currentStroke.size > 1) {
                    val paintToUse = if (isExplosiveMode) {
                        Paint(explosiveInkPaint)
                    } else {
                        Paint(inkPaint)
                    }
                    inkBarriers.add(Barrier(currentStroke.toList(), paintToUse, isExplosive = isExplosiveMode))
                    if (!isExplosiveMode) {
                        SynthAudio.playShoot()
                    }
                }
                currentStroke.clear()
                lastDrawPoint = null
            }
        }
        return true
    }

    private fun resetGame() {
        inkBarriers.clear()
        enemies.clear()
        particles.clear()
        shockwaves.clear()
        powerUps.clear()
        currentStroke.clear()
        score = 0
        wave = 1
        lives = 10
        currentInk = maxInk
        spawnTimer = 0f
        powerUpSpawnTimer = 0f
        timeFreezeActive = false
        inkBoostActive = false
    }
    
    fun release() {
        SynthAudio.release()
    }
}
