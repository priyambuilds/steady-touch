package dev.steadytouch

import kotlin.math.exp

/** Relative spatial weights, never a record of a pointer path. */
class Landings(private val profile:Profile?=null) {
    private class Region(var mean:Point=Point(0.0,0.0),var samples:Int=0,var last:Long=-1)
    private val zones=Array(3){Region()}
    private var previous:Char?=null
    private var release=-1L
    fun clear(){
        for(i in zones.indices)zones[i]=Region()
        previous=null
        release=-1
    }
    private fun offset(key:Char):Point {
        val p=profile?.offset(key) ?: return Point(0.0,0.0)
        return if(p.squared<=.36)p else Point(0.0,0.0)
    }
    fun estimate(t:Tap):Map<Char,Double>{
        val origin=centers[t.key] ?: return emptyMap()
        if(t.overlap || t.points.size<3 || t.points.any{!it.x.isFinite() || !it.y.isFinite()})
            return emptyMap()
        val point=t.at(0)*.3+t.at(1)*.45+t.at(2)*.25
        if((point-origin).squared>1.5)return emptyMap()
        val region=zones[(origin.x/3.4).toInt().coerceIn(0,2)]
        if(t.down-region.last !in 0..3500){region.samples=0;region.mean=Point(0.0,0.0)}
        val residual=point-origin-offset(t.key)
        val threshold=(profile?.window ?: 0).coerceIn(85,240)
        val bounce=previous==t.key && t.down-release in 0..threshold.toLong()
        val consistent=region.mean.x*residual.x+region.mean.y*residual.y>=0
        val drift=if(consistent && region.samples>=4)region.mean*.35 else Point(0.0,0.0)
        if(!bounce && residual.squared<=.16 && (t.at(1)-t.at(0)).squared<=.09){
            if(!consistent){region.mean=region.mean*.35;region.samples/=2}
            region.mean=region.mean*.73+residual*.27
            region.samples++
            region.last=t.down
        }
        previous=t.key
        release=t.up
        val spread=.27+minOf(.13,(t.at(1)-t.at(0)).squared)
        val scores=centers.entries.filter{ (it.value-origin).squared<=2.01 }.map{(key,p)->
            val variance=profile?.spread?.get(key)
            val sx=variance?.x?.takeIf { it.isFinite() }?.coerceIn(0.0,.1) ?: 0.0
            val sy=variance?.y?.takeIf { it.isFinite() }?.coerceIn(0.0,.1) ?: 0.0
            val delta=point-p-offset(key)-drift
            key to exp(-delta.x*delta.x/(spread+sx)-delta.y*delta.y/(spread+sy))
        }.sortedByDescending { it.second }.take(4).toMap().toMutableMap()
        scores.putIfAbsent(t.key,.01)
        val total=scores.values.sum()
        return scores.mapValues { it.value/total }
    }
}
