# Cleaner Pro v1.0.10 (Build 10)

### What's New
- **Firebase Auth & Verification**: Integrated `google-services.json`, **Continue with Google (Gmail)** via Credential Manager, and **Phone OTP Verification** (send, verify, resend) with Firestore profile sync.
- **1-Tap Storage Ring Optimize**: Added an animated circular **Optimize** button inside the Home storage ring that safely clears accessible app caches and verified temporary junk without touching personal photos, videos, or documents.
- **iOS-Smooth Navigation & Skeleton Loading**: Upgraded `NavHost` tab transitions to 180ms hardware-accelerated fade/slide, prevented redundant reloads on tab switches, and added skeleton loading placeholders.
- **Redesigned Onboarding & Settings**: Revamped the *"Make room for what matters"* onboarding experience, added a **Quick Start Guide** in Settings, and removed the restrictive folder-picker prompts in favor of automatic full deep storage scanning.
- **Play Protect & Security Hardening**: Removed `QUERY_ALL_PACKAGES` in favor of least-privilege `<queries>` and enforced `usesCleartextTraffic="false"`.
