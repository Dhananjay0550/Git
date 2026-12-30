package com.example.floatingroughpad

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import kotlin.math.max
import kotlin.math.min

class FloatingPadService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var panelParams: WindowManager.LayoutParams
    private var penView: SmoothDrawingView? = null
    private var currentColor = Color.rgb(23, 37, 84)
    private var currentWidth = 4f
    private var erasing = false

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        showBubble()
    }

    private fun startForegroundNotification() {
        val channelId = "rough_pad_service"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Floating Rough Pad", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else Notification.Builder(this)
        notification.setContentTitle("Floating Rough Pad")
            .setContentText("Floating drawing bubble is active")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
        startForeground(7, notification.build())
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun showBubble() {
        if (bubble != null) return
        val b = TextView(this).apply {
            text = "✎"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(37, 99, 235))
                setStroke(dp(1), Color.WHITE)
            }
            elevation = dp(8).toFloat()
            setOnClickListener { showPanel() }
        }
        bubbleParams = WindowManager.LayoutParams(dp(58), dp(58), overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16); y = dp(180)
        }
        b.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        sx=e.rawX; sy=e.rawY; ox=bubbleParams.x; oy=bubbleParams.y; moved=false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx=(e.rawX-sx).toInt(); val dy=(e.rawY-sy).toInt()
                        if (kotlin.math.abs(dx)+kotlin.math.abs(dy)>8) moved=true
                        bubbleParams.x=ox+dx; bubbleParams.y=oy+dy
                        wm.updateViewLayout(b,bubbleParams); return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) showPanel()
                        return true
                    }
                }
                return false
            }
        })
        bubble = b
        wm.addView(b, bubbleParams)
    }

    private fun showPanel() {
        if (panel != null) { panel!!.visibility = View.VISIBLE; bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }; bubble=null; return }
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }; bubble=null

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.WHITE); cornerRadius=dp(12).toFloat()
                setStroke(dp(1), Color.LTGRAY)
            }
            elevation = dp(10).toFloat()
            clipToOutline = true
        }
        val header = LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(5), dp(6), dp(5))
            setBackgroundColor(Color.rgb(38,52,73))
        }
        val title = TextView(this).apply {
            text="✏  My Rough Pad"; setTextColor(Color.WHITE); textSize=15f
        }
        val minimize = Button(this).apply {
            text="—"; textSize=17f; minWidth=dp(42); setPadding(0,0,0,0)
            setOnClickListener { hidePanelToBubble() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(minimize, LinearLayout.LayoutParams(dp(42), dp(38)))
        outer.addView(header)

        val tools = LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4)); setBackgroundColor(Color.rgb(245,247,250))
        }
        fun toolButton(label: String, action: () -> Unit): Button {
            return Button(this).apply {
                text=label; textSize=10f; minWidth=dp(42); setPadding(dp(2),0,dp(2),0)
                setOnClickListener { action() }
            }
        }
        tools.addView(toolButton("Pen") { erasing=false; penView?.setTool(false,currentColor,currentWidth) })
        tools.addView(toolButton("Eraser") { erasing=true; penView?.setTool(true,currentColor,currentWidth) })
        tools.addView(toolButton("Undo") { penView?.undo() })
        tools.addView(toolButton("Clear") { penView?.clear() })
        outer.addView(tools)

        val options = LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        val color = Button(this).apply {
            text="Colour"; textSize=11f
            setOnClickListener {
                val colors = intArrayOf(Color.BLACK, Color.BLUE, Color.RED, Color.GREEN, Color.MAGENTA)
                currentColor = colors[(colors.indexOf(currentColor)+1).let { if (it <= 0) 0 else it % colors.size }]
                penView?.setTool(erasing,currentColor,currentWidth)
                text = "Colour ●"
            }
        }
        val size = SeekBar(this).apply {
            max=18; progress=3
            setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    currentWidth=max(1,p).toFloat(); penView?.setTool(erasing,currentColor,currentWidth)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        options.addView(color)
        options.addView(TextView(this).apply { text="Pen size"; textSize=11f; setTextColor(Color.DKGRAY) })
        options.addView(size, LinearLayout.LayoutParams(0, dp(35), 1f))
        outer.addView(options)

        penView = SmoothDrawingView(this).apply { setTool(erasing,currentColor,currentWidth) }
        outer.addView(penView, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = TextView(this).apply {
            text="Drag header to move • Drag bottom-right corner to resize"
            textSize=10f; setTextColor(Color.DKGRAY); gravity=Gravity.CENTER
            setPadding(2,dp(4),2,dp(4)); setBackgroundColor(Color.rgb(248,250,252))
        }
        outer.addView(footer)

        panelParams = WindowManager.LayoutParams(dp(330), dp(430), overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply {
            gravity=Gravity.TOP or Gravity.START; x=dp(12); y=dp(110)
        }
        panel = outer
        wm.addView(outer,panelParams)
        header.setOnTouchListener(object: View.OnTouchListener {
            var sx=0f; var sy=0f; var ox=0; var oy=0
            override fun onTouch(v: View,e: MotionEvent): Boolean {
                when(e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=panelParams.x; oy=panelParams.y; return true }
                    MotionEvent.ACTION_MOVE -> {
                        panelParams.x=ox+(e.rawX-sx).toInt()
                        panelParams.y=oy+(e.rawY-sy).toInt()
                        wm.updateViewLayout(outer,panelParams); return true
                    }
                }
                return true
            }
        })
        val resizeHandle = View(this).apply {
            background = GradientDrawable().apply { setColor(Color.rgb(37,99,235)); cornerRadius=dp(3).toFloat() }
        }
        // A visible bottom-right drag handle is added as an overlay child.
        val handleParams = LinearLayout.LayoutParams(dp(24), dp(8)).apply {
            gravity=Gravity.END; rightMargin=dp(5); bottomMargin=dp(4)
        }
        outer.addView(resizeHandle,handleParams)
        resizeHandle.setOnTouchListener(object: View.OnTouchListener {
            var sx=0f; var sy=0f; var sw=0; var sh=0
            override fun onTouch(v: View,e: MotionEvent): Boolean {
                when(e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; sw=panelParams.width; sh=panelParams.height; return true }
                    MotionEvent.ACTION_MOVE -> {
                        panelParams.width=max(dp(230),sw+(e.rawX-sx).toInt())
                        panelParams.height=max(dp(250),sh+(e.rawY-sy).toInt())
                        try { wm.updateViewLayout(outer,panelParams) } catch (_: Exception) {}
                        return true
                    }
                }
                return true
            }
        })
    }

    private fun hidePanelToBubble() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel=null; penView=null
        showBubble()
    }

    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onDestroy() {
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

class SmoothDrawingView(context: Context) : View(context) {
    private data class Stroke(val path: Path, val paint: Paint)
    private val strokes = mutableListOf<Stroke>()
    private val undone = mutableListOf<Stroke>()
    private var activePath: Path? = null
    private var activePaint: Paint? = null
    private var lastX=0f; private var lastY=0f
    private var erase=false; private var ink=Color.BLACK; private var widthPx=4f
    private val bitmapPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    init { setLayerType(View.LAYER_TYPE_SOFTWARE, null); setBackgroundColor(Color.WHITE) }

    fun setTool(eraser:Boolean,color:Int,size:Float) {
        erase=eraser; ink=color; widthPx=size*resources.displayMetrics.density
    }
    fun undo() { if(strokes.isNotEmpty()){undone.add(strokes.removeAt(strokes.lastIndex)); invalidate()} }
    fun clear() { if(strokes.isNotEmpty()){undone.addAll(strokes);strokes.clear();invalidate()} }

    private fun newPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=if(erase) Color.WHITE else ink
        strokeWidth=if(erase) 28f*resources.displayMetrics.density else widthPx
        style=Paint.Style.STROKE; strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND
        isDither=true; isFilterBitmap=true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)
        strokes.forEach { canvas.drawPath(it.path,it.paint) }
        if(activePath!=null && activePaint!=null) canvas.drawPath(activePath!!,activePaint!!)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                activePath=Path().apply { moveTo(event.x,event.y) }
                activePaint=newPaint()
                lastX=event.x;lastY=event.y
                undone.clear()
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val path=activePath ?: return true
                // Use historical samples to reduce missed points and smooth the stroke.
                for(i in 0 until event.historySize) {
                    val x=event.getHistoricalX(i); val y=event.getHistoricalY(i)
                    val mx=(lastX+x)/2f; val my=(lastY+y)/2f
                    path.quadTo(lastX,lastY,mx,my);lastX=x;lastY=y
                }
                val x=event.x; val y=event.y
                val mx=(lastX+x)/2f; val my=(lastY+y)/2f
                path.quadTo(lastX,lastY,mx,my);lastX=x;lastY=y
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePath?.lineTo(event.x,event.y)
                if(activePath!=null && activePaint!=null) strokes.add(Stroke(activePath!!,activePaint!!))
                activePath=null;activePaint=null
                invalidate()
                return true
            }
        }
        return true
    }
}
