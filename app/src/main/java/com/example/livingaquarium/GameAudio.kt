package com.example.livingaquarium

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock

/** Activity-owned audio only. The wallpaper service never creates this class. */
class GameAudio(private val context:Context) {
    private val manager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private var player:MediaPlayer?=null
    private val pool=SoundPool.Builder().setMaxStreams(3)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val loaded=mutableSetOf<Int>()
    private val streams=mutableListOf<Int>()
    private val tapId:Int
    private val feedId:Int
    private val rewardId:Int
    private var active=false
    private var focused=false
    private var released=false
    private var requested=false
    private var music=40
    private var effects=70
    private var lastTap=0L
    private var lastFeed=0L
    private var lastReward=0L
    private var focusRequest:AudioFocusRequest?=null
    private val listener=AudioManager.OnAudioFocusChangeListener{change->
        if(!released){when(change){
            AudioManager.AUDIOFOCUS_GAIN->{focused=true;applyMusic()}
            AudioManager.AUDIOFOCUS_LOSS->{focused=false;requested=false;pauseSounds();applyMusic()}
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK->{focused=false;pauseSounds();applyMusic()}
            else->Unit
        }}
    }
    init {
        pool.setOnLoadCompleteListener{_,id,status->if(status==0)loaded.add(id)}
        tapId=pool.load(context,R.raw.aquarium_tap,1)
        feedId=pool.load(context,R.raw.aquarium_feed,1)
        rewardId=pool.load(context,R.raw.aquarium_reward,1)
    }
    private fun acquire(){
        if(released || requested || !active || (music==0&&effects==0))return
        val result=if(Build.VERSION.SDK_INT>=26){
            val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(listener).setWillPauseWhenDucked(true).build()
            focusRequest=request;manager.requestAudioFocus(request)
        }else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(listener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)
        }
        requested=result==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focused=requested
    }
    private fun abandon(){
        if(requested){
            if(Build.VERSION.SDK_INT>=26)focusRequest?.let{manager.abandonAudioFocusRequest(it)}
            else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(listener)
            }
        }
        requested=false;focused=false
    }
    fun volumes(musicPercent:Int,effectPercent:Int){
        music=musicPercent.coerceIn(0,100);effects=effectPercent.coerceIn(0,100)
        if(effects==0)pauseSounds()
        if(music==0&&effects==0)abandon() else acquire()
        applyMusic()
    }
    fun resume(){active=true;acquire();applyMusic()}
    fun pause(){active=false;pauseSounds();applyMusic();abandon()}
    private fun applyMusic(){
        if(released||!active||!focused||music==0){
            try{player?.let{if(it.isPlaying)it.pause()}}catch(_:IllegalStateException){}
            return
        }
        try{
            if(player==null)player=MediaPlayer.create(context,R.raw.aquarium_music,attributes,0)?.apply{isLooping=true}
            val volume=kotlin.math.sqrt(music/100f)*.90f
            player?.let{it.setVolume(volume,volume);if(!it.isPlaying)it.start()}
        }catch(_:Exception){player?.release();player=null}
    }
    private fun pauseSounds(){for(id in streams)pool.stop(id);streams.clear()}
    fun play(cue:String){
        if(released||!active||!focused||effects<=0)return
        val now=SystemClock.elapsedRealtime()
        val id=when(cue){
            "feed"->{if(now-lastFeed<220)return;lastFeed=now;feedId}
            "gold","purchase","rare","level"->{if(now-lastReward<380)return;lastReward=now;rewardId}
            else->{if(now-lastTap<85)return;lastTap=now;tapId}
        }
        if(id !in loaded)return
        val v=effects/100f*(if(cue=="tap").50f else .70f)
        val rate=when(cue){"rare"->1.18f;"level"->.94f;"purchase"->1.08f;else->1f}
        val stream=pool.play(id,v,v,1,0,rate)
        if(stream!=0){streams.add(stream);if(streams.size>12)streams.removeAt(0)}
    }
    fun release(){if(released)return;pause();released=true;player?.release();player=null;pool.release()}
}
