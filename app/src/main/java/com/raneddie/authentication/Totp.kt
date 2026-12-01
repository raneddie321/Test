package com.raneddie.authentication

import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class AuthAccount(val issuer: String, val label: String, val secret: String)

object Totp {
 private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
 fun generate(base32Secret: String, epochSeconds: Long = System.currentTimeMillis() / 1000): String {
  val key = decodeBase32(base32Secret)
  require(key.isNotEmpty())
  val counter = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(epochSeconds / 30L).array()
  val hash = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(key, "HmacSHA1")) }.doFinal(counter)
  val offset = hash.last().toInt() and 0x0f
  val binary = ((hash[offset].toInt() and 0x7f) shl 24) or ((hash[offset+1].toInt() and 0xff) shl 16) or ((hash[offset+2].toInt() and 0xff) shl 8) or (hash[offset+3].toInt() and 0xff)
  return (binary % 1_000_000).toString().padStart(6, '0')
 }
 fun parseOtpAuth(value: String): AuthAccount {
  val uri = URI(value.trim()); require(uri.scheme == "otpauth" && uri.host == "totp")
  val params = (uri.rawQuery ?: "").split('&').mapNotNull { val pair=it.split('=',limit=2); if(pair.size==2) URLDecoder.decode(pair[0],"UTF-8") to URLDecoder.decode(pair[1],"UTF-8") else null }.toMap()
  val secret = params["secret"]?.uppercase()?.replace(" ","") ?: error("Missing secret")
  decodeBase32(secret)
  val label = URLDecoder.decode(uri.rawPath.removePrefix("/"),"UTF-8")
  return AuthAccount(params["issuer"] ?: label.substringBefore(':',"Authenticator"), label.substringAfter(':',label), secret)
 }
 fun decodeBase32(value: String): ByteArray {
  val clean=value.uppercase().replace("=","").replace(" ","").replace("-","")
  require(clean.isNotEmpty() && clean.all { it in ALPHABET })
  var buffer=0; var bits=0; val out=ArrayList<Byte>()
  clean.forEach { c -> buffer=(buffer shl 5) or ALPHABET.indexOf(c); bits+=5; if(bits>=8){bits-=8;out.add(((buffer shr bits) and 255).toByte())} }
  return out.toByteArray()
 }
}
