# Rhino usa reflexión para cargar partes de sí mismo: se conserva el motor (sin sus herramientas de consola)
-keep class !org.mozilla.javascript.tools.**,org.mozilla.javascript.** { *; }

# partes de Java de escritorio que Rhino menciona y Android no tiene; el motor aislado no las usa
-dontwarn java.awt.**
-dontwarn java.beans.**
-dontwarn javax.swing.**
-dontwarn javax.script.**
-dontwarn javax.lang.model.**
-dontwarn jdk.dynalink.**
-dontwarn org.mozilla.javascript.**
