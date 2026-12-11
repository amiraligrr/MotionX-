# MotionX release rules. Keep the serialized project model reflective-free; these
# rules only protect APIs used by the stores' billing bridges.
-keep class ir.amiraligrr.motionx.integrations.billing.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
