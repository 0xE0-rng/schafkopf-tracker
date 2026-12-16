# Keep domain models & enums persisted by name / parsed with valueOf()
-keep class eu.neondrift.schafkopf.domain.model.** { *; }
-keep enum eu.neondrift.schafkopf.domain.model.** { *; }

# Keep WebRTC JNI classes & native observer callbacks
-keep class org.webrtc.** { *; }
-keep class * implements org.webrtc.PeerConnection$Observer { *; }
-keep class * implements org.webrtc.DataChannel$Observer { *; }
-keep class * implements org.webrtc.SdpObserver { *; }
