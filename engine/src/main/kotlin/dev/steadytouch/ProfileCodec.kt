package dev.steadytouch

import java.io.*

/** Fixed layout. New versions retain the original order of Latin key statistics. */
object ProfileCodec {
    fun encode(profile: Profile): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun point(p: Point) { out.writeDouble(p.x); out.writeDouble(p.y) }
            val extended=profile.learning.context.any { it!=0 }
            out.writeInt(if(extended) 5 else if(profile.spread.isEmpty()) 3 else 4)
            if(extended) {
                out.writeBoolean(profile.spread.isNotEmpty())
                require(profile.learning.context.size==RepairKind.entries.size)
                for(n in profile.learning.context) out.writeByte(n.also { require(it in -3..8) })
            }
            out.writeInt(profile.mode)
            point(profile.bias)
            out.writeLong(profile.window)
            out.writeInt(profile.count)
            centers.keys.forEach { point(profile.offsets[it] ?: profile.bias) }
            out.writeDouble(profile.axisWeight)
            out.writeInt(profile.learning.updates)
            for (k in centers.keys) {
                val a = profile.learning[k]
                point(a.shift)
                out.writeDouble(a.caution)
                out.writeDouble(a.repeatScale)
            }
            profile.motor.weights.forEach { out.writeDouble(it) }
            out.writeDouble(profile.motor.variance)
            if(profile.spread.isNotEmpty()) for(k in centers.keys) {
                val s=profile.spread.getValue(k)
                out.writeDouble(s.x)
                out.writeDouble(s.y)
            }
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): Profile = DataInputStream(bytes.inputStream()).use { input ->
        val version = input.readInt()
        require(version in 1..5)
        val hasSpread=version==4 || (version==5 && input.readBoolean())
        val context=List(RepairKind.entries.size) {
            if(version==5) input.readByte().toInt().also { require(it in -3..8) } else 0
        }
        fun point(limit: Double) = Point(input.readDouble(),input.readDouble()).also {
            require(it.squared <= limit * limit + 1e-8)
        }
        val mode = input.readInt()
        val bias = point(.36)
        val window = input.readLong()
        val count = input.readInt()
        require(mode in 0..2 && window in 0..120 && count in 12..60)
        val offsets = centers.keys.associateWith { point(.4) }
        val weight = if (version >= 2) input.readDouble() else 1.0
        val updates = if (version >= 2) input.readInt() else 0
        require(weight in .7..1.4 && updates in 0..1_000_000)
        val learned = if (version == 1) emptyMap() else centers.keys.associateWith {
            val a = Adjustment(point(.12), input.readDouble(), input.readDouble())
            require(a.caution in 0.0..0.65 && a.repeatScale in 0.0..1.0)
            a
        }.filterValues { it != Adjustment() }
        val motor=if(version<3) Motor() else Motor(List(Motor.prior.size) { i ->
            input.readDouble().also { require(kotlin.math.abs(it-Motor.prior[i])<=.851) }
        },input.readDouble().also { require(it in .055.. .18) })
        fun variance()=input.readDouble().also { require(it in .035.. .18) }
        val spread=if(hasSpread) centers.keys.associateWith { Spread(variance(),variance()) } else emptyMap()
        require(input.available() == 0)
        Profile(mode,bias,offsets,window,count,Learning(learned,updates,context),weight,motor,spread)
    }
}
