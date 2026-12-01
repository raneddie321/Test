package com.raneddie.authentication

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecretStore(context: Context) {
 private val prefs=context.getSharedPreferences("raneddie_auth_store",Context.MODE_PRIVATE)
 private val alias="raneddie_auth_aes_key"
 private fun key(): SecretKey {
  val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (ks.getKey(alias,null) as? SecretKey)?.let { return it }
  val gen=KeyGenerator.getInstance("AES","AndroidKeyStore")
  gen.init(android.security.keystore.KeyGenParameterSpec.Builder(alias,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 fun save(accounts: List<AuthAccount>) {
  val json=JSONArray().apply { accounts.forEach { put(JSONObject().put("issuer",it.issuer).put("label",it.label).put("secret",it.secret)) } }.toString().toByteArray()
  val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key()); val encrypted=cipher.doFinal(json)
  prefs.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).putString("data",Base64.encodeToString(encrypted,Base64.NO_WRAP)).apply()
 }
 fun load(): List<AuthAccount> = runCatching {
  val iv=Base64.decode(requireNotNull(prefs.getString("iv",null)),Base64.NO_WRAP); val data=Base64.decode(requireNotNull(prefs.getString("data",null)),Base64.NO_WRAP)
  val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv)); val arr=JSONArray(String(cipher.doFinal(data)))
  (0 until arr.length()).map { val x=arr.getJSONObject(it); AuthAccount(x.getString("issuer"),x.getString("label"),x.getString("secret")) }
 }.getOrDefault(emptyList())
}
