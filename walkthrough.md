# Security Summary

**Reviewed Files**: 22
**Issues Resolved**: 8

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Admin Role Takeover | `firestore.rules` | 51, 247 | `isCurrentMessManager` and `/messes/{messId}` update rules allowed blanket bypasses for `^pending_.*` UIDs or any write matching `incoming().managerUid == request.auth.uid`, letting signed-in users hijack mess admin rights. | High | Fixed | Replaced bypasses with `isPlaceholderUid`, `isPlaceholderEmail`, `isMessUnclaimed`, and strict `isCallerRegisteredEmail` verification so only the active manager (or initial bootstrap on an unclaimed mess) can update `/messes/{messId}`. |
| Privilege Escalation | `firestore.rules` | 264 | Any signed-in user could write arbitrary keys or `role: "MANAGER"` into their own `/messes/{messId}/authorized_members/{uid}` document. | High | Fixed | Added strict `.keys().hasOnly(...)` allowlists, verified email binding, and forced non-managers to `role == 'MEMBER'` on create and immutable `'MEMBER'` role on update. |
| Destructive Data Reset Bypass | `app/src/main/java/com/example/ui/MessViewModel.kt` | 1568 | `resetMessData` only aborted when `verifyAdminPassword` returned `Result.failure`, whereas an incorrect password returns `Result.success(false)`—letting an empty or wrong password trigger mess reset. | High | Fixed | Required a non-blank password and verified `passRes.isSuccess && passRes.getOrNull() == true` before wiping mess collections; removed unused `resetPasswordWithEmail` stub and `"Admin123@"` transfer fallback. |
| Unsalted Password Hashing & Raw Prefs Storage | `app/src/main/java/com/example/data/repository/MessRepository.kt` | 52, 157 | Admin passwords used unsalted SHA-256 and raw password hashes were persisted directly into `SharedPreferences` (`admin_pw_hash`), with fallback to `"manager_placeholder"` when unauthenticated. | High | Fixed | Upgraded password storage to 16-byte randomly salted `PBKDF2WithHmacSHA256` (100,000 iterations) with constant-time comparison, replaced `admin_pw_hash` with a UID-scoped `admin_session_digest`, and threw an error on missing auth in `requireUserId()`. |
| Admin Backup Snapshot Exposure | `firestore.rules` | 354 | `/messes/{messId}/backups/{backupId}` permitted `get` and `list` access to all signed-in mess users rather than restricting snapshots containing full mess JSON backups to the admin. | Medium | Fixed | Restricted `backups` `get` and `list` strictly to `isCurrentMessManager(messId)` and gated `MessViewModel.backupsState` behind active admin authentication. |
| Unallowlisted Profile Fields | `firestore.rules` | 198 | `/user_profiles/{userId}` did not enforce strict key allowlists or immutable `uid`/`email`/`createdAt` constraints on profile creation and updates. | Medium | Fixed | Enforced strict key allowlists (`hasOnly`), immutable identity fields (`uid`, `email`, `createdAt`), and non-null token email matching while keeping `allow list: if false`. |
| Production OTP On-Screen Exposure | `app/src/main/java/com/example/ui/components/Admin3TierSecurityDialog.kt` | 113, 217 | Recovery OTP generation preview and helper code could be surfaced without strict debug gating. | Medium | Fixed | Gated `AdminOtpService.getActiveOtpForTesting()` and all on-screen OTP preview/auto-fill helpers behind `BuildConfig.DEBUG`, used `MessageDigest.isEqual` for OTP comparison, and routed release OTPs solely to the registered admin Gmail webhook. |
| Unencrypted Cloud Backup of Session Data | `app/src/main/AndroidManifest.xml` | 9 | App cloud backup rules did not explicitly disable backup or exclude session `SharedPreferences` files. | Medium | Fixed | Set `android:allowBackup="false"` and explicitly excluded `messmate_session_prefs.xml`, `sharedpref`, and `database` in `backup_rules.xml` and `data_extraction_rules.xml`. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Google Sign-In & Credential Manager | `app/src/main/java/com/example/ui/screens/AuthScreen.kt` | Authentication uses Google Sign-In (`GetSignInWithGoogleOption`) exclusively with zero anonymous or unauthenticated database access. |
| Immutable Audit & Deposit History | `firestore.rules` | Both `audit_logs`, `deposit_histories`, and `admin_history` allow `create` only by the verified mess manager with `performedBy` matching the authenticated token and deny `update` and `delete` for all users (`if false`). |
| Private Admin Loans Isolation | `firestore.rules` | `loans` denies all reads, lists, and writes to regular members and unauthenticated callers; only `isCurrentMessManager` passes, backed by positive/negative emulator tests. |
| 24-Hour Auto-Lock Policy | `app/src/main/java/com/example/util/AntiCorruptionPolicy.kt` | Daily meal, bazaar expense, utility, and deposit records enforce a strict 24-hour lock window from creation/first update to prevent retroactive tampering. |
| Secrets & Webhook Configuration | `.env.example` / `app/build.gradle.kts` | `OTP_EMAIL_WEBHOOK_URL` is injected via `BuildConfig` from secrets rather than hardcoded in source files. |

---

## PoC Verification

### 1. Mess Admin Role Takeover via `managerUid` Overwrite
#### Summary
| Field | Value |
|---|---|
| Issue Type | Broken Access Control / Privilege Escalation |
| Impact | High |
| Affected File | `firestore.rules:247` |
| Test Scenario | Signed-in attacker `member_456` sends `messes/main_mess.update({ managerUid: "member_456", managerEmail: "attacker@test.com" })` on an already-managed mess. |

#### How It Was Fixed
Removed the `incoming().managerUid == request.auth.uid` and `managerUid.matches('^pending_.*')` bypasses from `/messes/{messId}` updates and `isCurrentMessManager`. Updates now require the caller to already satisfy `isCurrentMessManager(messId)` or for `existing()` to satisfy `isMessUnclaimed(existing())` (both UID and email blank/placeholder).

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Attacker `member_456` sends `.update({ managerUid: "member_456", managerEmail: "attacker@test.com" })` on `messes/main_mess`. | Enters `match /messes/{messId}` `allow update` at `firestore.rules:247`. |
| 2 | `isCurrentMessManager('main_mess')` checks `existing.managerUid == "manager_123"` (`!= "member_456"`), `isCallerRegisteredEmail` (`"manager@test.com" != "attacker@test.com"`), and `authorized_members/member_456.role == "MANAGER"` (false). | Returns `false`. |
| 3 | Fallback branch checks `isMessUnclaimed(existing())` at `firestore.rules:254`: `isPlaceholderUid("manager_123")` and `isPlaceholderEmail("manager@test.com")` both evaluate `false`. | **Handled Safely (`PERMISSION_DENIED` verified in `firestore.test.js`)** |

#### Conclusion
**Fix Verified** - Third-party authenticated users can no longer claim or overwrite management ownership once a valid manager is registered.

---

### 2. Self-Promotion to `MANAGER` in `authorized_members`
#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Role Enforcement / Privilege Escalation |
| Impact | High |
| Affected File | `firestore.rules:264` |
| Test Scenario | Signed-in member `member_456` creates or updates `messes/main_mess/authorized_members/member_456` with `{ uid: "member_456", email: "member@test.com", role: "MANAGER" }`. |

#### How It Was Fixed
Non-managers writing their own `authorized_members/{memberUid}` document are restricted by strict field allowlists (`.keys().hasOnly(...)`), token email matching, `incoming().role == 'MEMBER'` on create, and `incoming().role == existing().role && incoming().role == 'MEMBER'` on update.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `member_456` calls `.set({ ..., role: "MANAGER" })` on `/messes/main_mess/authorized_members/member_456`. | Enters `allow create` at `firestore.rules:267`. |
| 2 | `isCurrentMessManager(messId)` returns `false`. | Falls through to member self-registration clause (`firestore.rules:270-274`). |
| 3 | Checks `incoming().role == 'MEMBER'` (`"MANAGER" == "MEMBER"`). | Evaluates `false` -> **`PERMISSION_DENIED` (verified in `firestore.test.js`)**. |

#### Conclusion
**Fix Verified** - Only an active manager can assign or promote another user to the `MANAGER` role.

---

### 3. Destructive Reset with Wrong Password & Legacy Fallback
#### Summary
| Field | Value |
|---|---|
| Issue Type | Broken Authentication Logic |
| Impact | High |
| Affected File | `app/src/main/java/com/example/ui/MessViewModel.kt:1568` |
| Test Scenario | Admin session attempts `resetMessData(adminPasswordInput = "WrongPass", ...)` or calls `transferManagerWithPassword` with `"Admin123@"`. |

#### How It Was Fixed
Updated `resetMessData` to reject blank inputs immediately and check `passRes.isFailure || passRes.getOrNull() != true`. Removed `"Admin123@"` from `transferManagerWithPassword`, added `requireAdminOrShowError()`, and removed the dead `resetPasswordWithEmail` stub returning `true`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Caller invokes `resetMessData("WrongPass", ...)` at `MessViewModel.kt:1547`. | `cleanPass` is non-blank; calls `repository.verifyAdminPassword(messId, cleanPass)` at line 1576. |
| 2 | `MessRepository.verifyPasswordHash` returns `false` against stored PBKDF2 hash, yielding `Result.success(false)`. | Control returns to `MessViewModel.kt:1577`. |
| 3 | Condition `if (passRes.isFailure || passRes.getOrNull() != true)` triggers (`false != true`). | **Aborts reset before `resetMessDataWithBackup` is called.** |

#### Conclusion
**Fix Verified** - Incorrect or blank passwords strictly block data resets and manager transfers.

---

### 4. Salted PBKDF2 Hashing, Session Digest & Backup Exclusion
#### Summary
| Field | Value |
|---|---|
| Issue Type | Weak Credential Storage & Local Exposure |
| Impact | High |
| Affected File | `app/src/main/java/com/example/data/repository/MessRepository.kt:52,157` |
| Test Scenario | Inspect generated password hash in Firestore, saved value in `messmate_session_prefs`, and backup manifest inclusion. |

#### How It Was Fixed
Replaced unsalted SHA-256 with 16-byte random salted `PBKDF2WithHmacSHA256` (100,000 iterations) while preserving verification compatibility for legacy hashes. Stored a UID-bound `admin_session_digest` instead of `admin_pw_hash` in `SharedPreferences` and disabled cloud backup (`android:allowBackup="false"`).

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `hashAdminPassword("Admin@123")` generates 16 random bytes via `SecureRandom` (`MessRepository.kt:54`) and derives a 256-bit PBKDF2 key (`lines 55-72`). | Produces unique `pbkdf2_sha256$100000$<salt>$<hash>`. |
| 2 | `saveAdminSession(uid, email, hash)` computes `computeSessionDigest(uid, hash)` (`line 158`), writes `admin_session_digest`, and calls `.remove("admin_pw_hash")` (`line 163`). | Password hash is never written to local preferences. |
| 3 | Android backup manager checks `AndroidManifest.xml:9` (`allowBackup="false"`) and `backup_rules.xml:3`. | **Session preferences and local cache excluded from device backups.** |

#### Conclusion
**Fix Verified** - Stored password hashes resist rainbow-table cracking and local preference backups no longer retain raw password hashes.

---

### 5. Backup Snapshots & User Profile Isolation
#### Summary
| Field | Value |
|---|---|
| Issue Type | Excessive Data Exposure |
| Impact | Medium |
| Affected File | `firestore.rules:198,354` |
| Test Scenario | Non-manager `member_456` queries `messes/main_mess/backups` or `user_profiles`, or injects `role: "ADMIN"` on profile creation. |

#### How It Was Fixed
Restricted `backups` `get, list` to `isCurrentMessManager(messId)`, gated `backupsState` listener in `MessViewModel` behind admin authentication, kept `user_profiles` `allow list: if false`, and added `.keys().hasOnly(['uid', 'email', 'displayName', 'createdAt', 'lastActiveAt'])` on `user_profiles`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `member_456` calls `.collection("messes").doc("main_mess").collection("backups").get()`. | Enters `match /backups/{backupId}` `allow get, list` at `firestore.rules:355`. |
| 2 | `isCurrentMessManager('main_mess')` checks member UID/email against registered manager. | Returns `false` (`PERMISSION_DENIED`). |
| 3 | `member_456` sends `.collection("user_profiles").doc("member_456").set({ ..., role: "ADMIN" })`. | Blocked by `.keys().hasOnly(...)` at `firestore.rules:210` (`PERMISSION_DENIED`, verified in `firestore.test.js`). |

#### Conclusion
**Fix Verified** - Full mess JSON backups and user directory listings remain inaccessible to non-manager accounts.

---

### 6. Release Build OTP Handling
#### Summary
| Field | Value |
|---|---|
| Issue Type | Authentication Helper Exposure in Release Builds |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/components/Admin3TierSecurityDialog.kt:113,217` |
| Test Scenario | Release build (`BuildConfig.DEBUG == false`) opens `Admin3TierSecurityDialog` or invokes `AdminOtpService.getActiveOtpForTesting()`. |

#### How It Was Fixed
Wrapped on-screen OTP display/preview card and `getActiveOtpForTesting()` inside `if (com.example.BuildConfig.DEBUG)` guards and compared OTP digits with `MessageDigest.isEqual` while clearing `activeOtp` after 5 failed attempts.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `Admin3TierSecurityDialog` launches in release mode (`Admin3TierSecurityDialog.kt:114`). | `BuildConfig.DEBUG` is `false`; skips populating `displayedCode` and calls `AdminOtpService.sendOtpEmail` (`line 117`). |
| 2 | UI evaluates `if (com.example.BuildConfig.DEBUG)` (`line 217`). | On-screen OTP preview card is omitted. |
| 3 | If someone invokes `getActiveOtpForTesting()` (`AdminOtpService.kt:209`). | Returns `null` when `BuildConfig.DEBUG` is `false`. |

#### Conclusion
**Fix Verified** - In release builds, recovery OTP codes are never rendered on screen or exposed via test accessors.
