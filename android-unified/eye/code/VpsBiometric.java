package com.andrikmetal.eyelocal;

import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class VpsBiometric {
 private static final String STORE="AndroidKeyStore", ALIAS="andrik.sftp.biometric.v1";
 private static final int STRONG=BiometricManager.Authenticators.BIOMETRIC_STRONG;
 static boolean available(Context c){
  try{return c.getSystemService(BiometricManager.class).canAuthenticate(STRONG)==BiometricManager.BIOMETRIC_SUCCESS;}
  catch(RuntimeException e){return false;}
 }
 private static KeyStore keys()throws Exception{
  KeyStore ks=KeyStore.getInstance(STORE);ks.load(null);return ks;
 }
 static void forget()throws Exception{keys().deleteEntry(ALIAS);}
 static Cipher cipher(byte[] iv)throws Exception{
  KeyStore ks=keys();SecretKey key=(SecretKey)ks.getKey(ALIAS,null);
  if(iv==null&&key==null){
   KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,STORE);
   generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
    .setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG)
    .setInvalidatedByBiometricEnrollment(true).build());
   key=generator.generateKey();
  }
  if(key==null)throw new IllegalStateException();
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
  if(iv==null)cipher.init(Cipher.ENCRYPT_MODE,key);
  else cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,iv));
  return cipher;
 }
 static BiometricPrompt prompt(Home h,String title,Runnable cancelled){
  return new BiometricPrompt.Builder(h).setTitle(title).setAllowedAuthenticators(STRONG)
   .setNegativeButton("Отмена",h.getMainExecutor(),(d,w)->cancelled.run()).build();
 }
}
