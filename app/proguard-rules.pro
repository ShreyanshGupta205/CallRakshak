# Keep sherpa-onnx JNI classes and config data classes
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**

# Keep LiveKit & WebRTC JNI / reflection classes
-keep class io.livekit.android.** { *; }
-keep class livekit.** { *; }
-dontwarn livekit.org.webrtc.**
-dontwarn livekit.org.jni_zero.JniZeroJni

# Suppress compile-time javax.lang.model references pulled by shaded autovalue
-dontwarn javax.lang.model.SourceVersion
-dontwarn javax.lang.model.element.Element
-dontwarn javax.lang.model.element.ElementKind
-dontwarn javax.lang.model.element.Modifier
-dontwarn javax.lang.model.type.TypeMirror
-dontwarn javax.lang.model.type.TypeVisitor
-dontwarn javax.lang.model.util.SimpleTypeVisitor8

# Keep Android Telecom services and CallRakshak entry points
-keep class com.scamshield.app.telecom.DefaultDialerInCallService { *; }
-keep class com.scamshield.app.telecom.TelecomCallActionReceiver { *; }
-keep class com.scamshield.app.ui.incall.InCallActivity { *; }
-keep class com.scamshield.app.receiver.** { *; }
-keep class com.scamshield.app.service.** { *; }
