package com.example.livingaquarium

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioTrack
import android.media.AudioFormat
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock

/** Activity-owned audio only. The wallpaper service never creates this class. */
class GameAudio(private val context:Context) {
    private val manager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private var player:MediaPlayer?=null // compatibility fallback
    private var loop:AudioTrack?=null
    private var staticUnavailable=false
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
    private var ambientMode=0
    fun ambience(mode:Int){
        val next=mode.coerceIn(0,1);if(next==ambientMode)return
        ambientMode=next;loop?.release();loop=null;player?.release();player=null;staticUnavailable=false;applyMusic()
    }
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
    private fun createLoop():AudioTrack?{
        var track:AudioTrack?=null
        return try{
            val data=context.resources.openRawResource(if(ambientMode==1)R.raw.aquarium_water_loop else R.raw.aquarium_loop).use{it.readBytes()}
            val frames=data.size/4
            if(frames<48000||data.size%4!=0)return null
            val created=AudioTrack.Builder().setAudioAttributes(attributes)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(48000)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(data.size).build()
            track=created
            if(created.write(data,0,data.size,AudioTrack.WRITE_BLOCKING)!=data.size ||
                created.setLoopPoints(0,frames,-1)!=AudioTrack.SUCCESS){
                created.release();null
            }else created
        }catch(_:Exception){try{track?.release()}catch(_:Exception){};null}
    }
    private fun applyMusic(){
        if(released||!active||!focused||music==0){
            try{loop?.let{if(it.playState==AudioTrack.PLAYSTATE_PLAYING)it.pause()}}catch(_:IllegalStateException){}
            try{player?.let{if(it.isPlaying)it.pause()}}catch(_:IllegalStateException){}
            return
        }
        val volume=kotlin.math.sqrt(music/100f)*.90f
        if(!staticUnavailable){
            try{
                if(loop==null)loop=createLoop()
                val track=loop
                if(track!=null){
                    track.setVolume(volume)
                    if(track.playState!=AudioTrack.PLAYSTATE_PLAYING)track.play()
                    return
                }
            }catch(_:Exception){try{loop?.release()}catch(_:Exception){};loop=null}
            staticUnavailable=true
        }
        // Older vendor audio stacks may refuse static looping; the same edited
        // crossfaded composition is also included in compressed form.
        try{
            if(player==null)player=MediaPlayer.create(context,if(ambientMode==1)R.raw.aquarium_water else R.raw.aquarium_music,attributes,0)?.apply{isLooping=true}
            player?.let{it.setVolume(volume,volume);if(!it.isPlaying)it.start()}
        }catch(_:Exception){player?.release();player=null}
    }
    private fun pauseSounds(){for(id in streams)pool.stop(id);streams.clear()}
    fun play(cue:String){
        if(released||!active||!focused||effects<=0)return
        val now=SystemClock.elapsedRealtime()
        val id=when(cue){
            "feed"->{if(now-lastFeed<220)return;lastFeed=now;feedId}
            "rarity0"->{if(now-lastReward<240)return;lastReward=now;tapId}
            "rarity1"->{if(now-lastReward<240)return;lastReward=now;feedId}
            "gold","purchase","rare","level","rarity2","rarity3","rarity4","award","care","supporter"->{if(now-lastReward<240)return;lastReward=now;rewardId}
            else->{if(now-lastTap<85)return;lastTap=now;tapId}
        }
        if(id !in loaded)return
        val v=effects/100f*(if(cue=="tap").50f else .70f)
        val rate=when(cue){"rarity0"->.90f;"rarity1"->1.13f;"rarity2"->1.22f;"rarity3"->1.04f;"rarity4"->.87f;"rare"->1.18f;"level"->.94f;"purchase"->1.08f;"care"->1.28f;"supporter"->.92f;else->1f}
        val stream=pool.play(id,v,v,1,0,rate)
        if(stream!=0){streams.add(stream);if(streams.size>12)streams.removeAt(0)}
    }
    fun release(){if(released)return;pause();released=true;loop?.release();loop=null;player?.release();player=null;pool.release()}
}
