# Keep Room generated database classes and entities
-keep class androidx.room.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.model.** { *; }

# Keep Coil / org.json safely
-dontwarn org.json.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
