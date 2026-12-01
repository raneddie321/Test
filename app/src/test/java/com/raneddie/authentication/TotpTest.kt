package com.raneddie.authentication
import org.junit.Assert.assertEquals
import org.junit.Test
class TotpTest {
 @Test fun rfc6238Vectors() {
  val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
  assertEquals("287082", Totp.generate(secret, 59))
  assertEquals("081804", Totp.generate(secret, 1111111109))
  assertEquals("050471", Totp.generate(secret, 1111111111))
 }
}
