package com.hayalos.launcher.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Real, non-intercepting vector overlay in an already enabled AccessibilityService. */
internal class HayCastPointerOverlay(private val context:Context,private val windowAllowed:()->Boolean){
    private val main=Handler(Looper.getMainLooper())
    private val wm=context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var owner:Any?=null
    private var view:CursorView?=null
    private var params:WindowManager.LayoutParams?=null
    private val idleHide=Runnable{removeOnMain()}
    private fun removeOnMain():Boolean{
        main.removeCallbacks(idleHide)
        val cursor=view
        if(cursor==null){owner=null;params=null;return true}
        runCatching{wm.removeViewImmediate(cursor)}
        if(cursor.isAttachedToWindow){main.postDelayed(idleHide,200L);return false}
        view=null;owner=null;params=null
        return true
    }
    fun hide(grant:Any?=null){
        val action=Runnable{if(grant==null||owner===grant)removeOnMain()}
        if(Looper.myLooper()==Looper.getMainLooper())action.run()else main.post(action)
    }
    /** HTTP worker waits for actual attachment/update, never long-blocks Android's main thread. */
    fun request(grant:Any,x:Double,y:Double,visible:Boolean,authorized:()->Boolean):Boolean{
        if(Looper.myLooper()==Looper.getMainLooper()||!x.isFinite()||!y.isFinite()||x !in 0.0..1.0||y !in 0.0..1.0)return false
        val live=AtomicBoolean(true);val answer=AtomicBoolean(false);val latch=CountDownLatch(1)
        fun finish(ok:Boolean){if(live.compareAndSet(true,false)){answer.set(ok);latch.countDown()}}
        fun fresh()=live.get()&&runCatching{authorized()}.getOrDefault(false)
        main.post{
            if(!fresh()){finish(false);return@post}
            runCatching{applyOnMain(grant,x,y,visible,::fresh,::finish)}.onFailure{if(owner===grant)removeOnMain();finish(false)}
        }
        val completed=try{latch.await(850L,TimeUnit.MILLISECONDS)}catch(_:InterruptedException){Thread.currentThread().interrupt();false}
        if(!completed){live.set(false);return false}
        return answer.get()
    }
    private fun applyOnMain(grant:Any,x:Double,y:Double,visible:Boolean,fresh:()->Boolean,finish:(Boolean)->Unit){
        if(!fresh()){finish(false);return}
        if(!visible){finish(if(owner==null||owner===grant)removeOnMain()else false);return}
        if(!windowAllowed()||!com.hayalos.launcher.HayCastPointerPrefs.enabled(context)){if(owner===grant)removeOnMain();finish(false);return}
        // A second phone cannot steal a visible pointer from the current owner.
        if(owner!=null&&owner!==grant){finish(false);return}
        val metrics=context.resources.displayMetrics
        val width=metrics.widthPixels;val height=metrics.heightPixels
        if(width<=0||height<=0){finish(false);return}
        val size=(30f*metrics.density).toInt().coerceIn(24,96).coerceAtMost(minOf(width,height))
        val px=(x*width-size/2).toInt().coerceIn(0,width-size)
        val py=(y*height-size/2).toInt().coerceIn(0,height-size)
        val old=view
        if(old!=null){
            val layout=params
            if(layout==null||!old.isAttachedToWindow){removeOnMain();finish(false);return}
            layout.x=px;layout.y=py;layout.width=size;layout.height=size
            if(!fresh()||!windowAllowed()){removeOnMain();finish(false);return}
            wm.updateViewLayout(old,layout)
            main.removeCallbacks(idleHide);main.postDelayed(idleHide,2200L)
            finish(old.isAttachedToWindow);return
        }
        val cursor=CursorView(context)
        val layout=WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.LEFT;this.x=px;this.y=py}
        owner=grant;view=cursor;params=layout
        var completed=false
        fun attached(){
            if(completed){if(view!==cursor&&cursor.isAttachedToWindow)runCatching{wm.removeViewImmediate(cursor)};return}
            if(!cursor.isAttachedToWindow)return
            completed=true
            if(owner!==grant||view!==cursor||!fresh()||!windowAllowed()){
                if(view===cursor)removeOnMain()else runCatching{wm.removeViewImmediate(cursor)}
                finish(false)
            }else{
                main.removeCallbacks(idleHide);main.postDelayed(idleHide,2200L)
                finish(true)
            }
        }
        cursor.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){attached()}
            override fun onViewDetachedFromWindow(v:View){}
        })
        try{wm.addView(cursor,layout);attached()}catch(_:Exception){completed=true;removeOnMain();finish(false);return}
        // Unattached or timed-out add never produces a successful acknowledgment.
        main.postDelayed({if(!completed){completed=true;if(view===cursor)removeOnMain();finish(false)}},650L)
    }
    private class CursorView(context:Context):View(context){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        init{isClickable=false;isFocusable=false;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS}
        override fun onDraw(canvas:Canvas){
            super.onDraw(canvas)
            val w=width.toFloat();val h=height.toFloat();val cx=w/2;val cy=h/2;val r=minOf(w,h)*.31f
            paint.style=Paint.Style.STROKE;paint.strokeWidth=4f*resources.displayMetrics.density;paint.color=Color.BLACK
            canvas.drawCircle(cx,cy,r,paint);canvas.drawLine(cx-r*1.4f,cy,cx+r*1.4f,cy,paint);canvas.drawLine(cx,cy-r*1.4f,cx,cy+r*1.4f,paint)
            paint.strokeWidth=1.8f*resources.displayMetrics.density;paint.color=Color.rgb(56,238,216)
            canvas.drawCircle(cx,cy,r,paint);canvas.drawLine(cx-r*1.4f,cy,cx+r*1.4f,cy,paint);canvas.drawLine(cx,cy-r*1.4f,cx,cy+r*1.4f,paint)
            paint.style=Paint.Style.FILL;paint.color=Color.WHITE;canvas.drawCircle(cx,cy,1.6f*resources.displayMetrics.density,paint)
        }
    }
}
