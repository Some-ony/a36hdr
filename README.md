# Galaxy Control

موديول LSPosed لهاتف SM-A366B (البناء A366BXXSDDZK4، Android 17).

- لا يعدّل أي قسم من النظام. الأثر الوحيد خارج التطبيق مفتاح `a36hdr_system_boot` في Settings.Global.
- مفتاح الطوارئ: `su -c setprop persist.a36hdr.disable 1` ثم إعادة التشغيل.
- بعد تحديث النظام قد تتغير الكلاسات. راجع السجلات بحثاً عن `hook FAILED`.
- مفتاح التوقيع `app/debug.keystore` للتطوير فقط. أبقِ المستودع خاصاً.

## الإصدار 2.0
خمس شاشات: الرئيسية، التطبيقات، الفحص، السجلات، الإعدادات.

## 13.0
- App selection moved to Settings (HDR, and 120/60 Hz per app).
- Card styles: Flat, Glass, Liquid. Vibration feedback. Save/restore settings.
- Camera beta switches: portrait effects, extra zoom, Camera Assistant.
- Download ring around the camera hole. Idea from hxreborn/punch-hole-download-progress (GPL-3.0); no code copied.
