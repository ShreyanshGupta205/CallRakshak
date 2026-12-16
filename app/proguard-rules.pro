# Keep sherpa-onnx JNI classes and config data classes
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**

# Keep LiveKit & WebRTC JNI / reflection classes
-keep class io.livekit.android.** { *; }
-keep class livekit.** { *; }
-dontwarn livekit.org.webrtc.**
