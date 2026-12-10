# Regras do R8 para o Lumen Play. As regras do proprio Media3 vem dentro dos AARs (proguard.txt).
# Sem ofuscar: o ganho e pequeno e os erros da TV ficam legiveis no logcat.
-dontobfuscate
-ignorewarnings
-dontwarn **
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Codigo do app inteiro (pequeno): telas, callbacks e classes criadas por nome.
-keep class com.lumen.play.** { *; }
