# EcoVision

**AI-Powered Smart Waste Management & Circular Economy Platform**

[![Build EcoVision Android App](https://github.com/nadeemmhdm/Eco-Vision/actions/workflows/android-build.yml/badge.svg)](https://github.com/nadeemmhdm/Eco-Vision/actions)
[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84.svg?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Backend](https://img.shields.io/badge/Backend-Supabase-3ECF8E.svg?logo=supabase&logoColor=white)](https://supabase.com/)

>**"Don't just classify waste. Price it and move it."**
> EcoVision connects households, doorstep pickup agents, recycling companies, and platform governance into one unified, verified loop.

## Overview

EcoVision is a native Android platform (Kotlin, Jetpack Compose) that digitises the full waste-recycling chain: households scan and sell waste, verified agents collect and weigh it at the doorstep, a godown acceptance gate certifies stock, and recycling companies buy verified lots in bulk. A Supabase backend and an Admin governance desk keep every step audited.

## Table of Contents

1. [Overview](#overview)
2. [Demo Accounts](#demo-accounts)
3. [System Architecture](#visual-workflow--system-architecture)
4. [Roles](#core-connected-roles)
5. [Features](#key-platform-features--workflows)
6. [Database Schema](#database-schema-supabase--postgres)
7. [Tech Stack](#tech-stack)
8. [Build & Run](#building--running)
9. [Changelog](CHANGELOG.md)
10. [Contributing](CONTRIBUTING.md)

---

## Download
[![Download APK](https://img.shields.io/badge/Download-EcoVision%20APK-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/nadeemmhdm/Eco-Vision/releases)
- **Direct APK Download:** [app-debug.apk (v1.0.1)](https://github.com/nadeemmhdm/Eco-Vision/releases/download/v1.0.1/app-debug.apk)
- **All Releases:** [GitHub Releases Page](https://github.com/nadeemmhdm/Eco-Vision/releases)

## Demo Accounts
| Role | Username | Password | Key Features to Test |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `ecopass123` | Maintenance Mode toggle, KYC verification desk, Dynamic pricing slabs |
| **User** | `adhil` | `userpass123` | AI Waste Scanner, Upcycled P2P store, Virtual bin (₹100 threshold), Leaf Coins |
| **Agent** | `rahul_agent` | `agentpass123` | Assigned zone pickups, doorstep scale spot weighing, Godown Stock acceptance gate |
| **Company** | `greenloop_co` | `companypass123` | B2B godown stock feed, pooled multi-household lots, bulk purchase manifest & ESG |

---

## Visual Workflow & System Architecture

```mermaid
flowchart TD
    Start["Open EcoVision App"] --> AuthChoice{"New or Existing?"}

    %% Sign Up Branch
    AuthChoice -->|Sign Up| SignUp["Collect: Name, Username, Mobile, Password, Role"]
    SignUp --> RoleCheck{"Role == Agent?"}
    RoleCheck -->|Yes| AddVehicle["Enter Vehicle Number & Zone"]
    RoleCheck -->|No| RefCheck["Optional Referral Code → Bonus Leaf Coins"]
    AddVehicle --> SaveUser["Save to Database → Pending Admin Verify"]
    RefCheck --> SaveUser
    SaveUser --> AdminVerify

    %% Sign In Branch
    AuthChoice -->|Sign In| Identifier["Enter Username OR Mobile Number"]
    Identifier --> DetectInput{"Is 10-Digit Mobile?"}
    DetectInput -->|Yes| SendOTP["Send SMS OTP"]
    SendOTP --> VerifyOTP["Verify 6-Digit OTP"]
    VerifyOTP --> DashboardRouter{"Route by Role"}
    DetectInput -->|No| EnterPass["Enter Password"]
    EnterPass --> VerifyPass["Verify Credentials"]
    VerifyPass --> DashboardRouter

    %% Admin Subgraph
    subgraph ADMIN["ADMIN DASHBOARD"]
        AdminVerify["Verify Users, Companies & Agents + Vehicle No."]
        AdminConfig["Set Live Market Rates, Min Pickup Limit, Agent Areas & Allowed Days"]
        AdminMonitor["Monitor Total Waste, Godown Stock & Agent Reports"]
        AdminVerify --> AdminConfig --> AdminMonitor
    end

    %% User Subgraph
    subgraph USER["USER DASHBOARD — Household / Seller"]
        ScanWaste["Scan Waste via AI Camera"]
        AIResult["AI Identifies Material, Confidence & DIY/Upcycle Ideas"]
        LowConf{"Confidence < 70%?"}
        ManualEdit["User Confirms / Edits Category"]
        UserPath{"Choose Action"}
        CalcEst["Enter Est. Weight → Show Est. Amount + Scale Disclaimer"]
        MinCheck{"Amount >= Min Limit?"}
        VirtualBin["Save to Virtual Bin & Accumulate"]
        ReqPickup["Request Pickup + View Area Agent & Vehicle No."]
        ListUpcycle["List Upcycled Product in Marketplace"]
        Bargain["Other Users Bargain Price & Buy"]
        RateAgent["Rate & Public Review Agent within 12 Hrs + Report Option"]
        LeafWallet["Leaf Coins Wallet: Earn by Weight & Referrals → Redeem Cash/Voucher"]

        ScanWaste --> AIResult --> LowConf
        LowConf -->|Yes| ManualEdit --> UserPath
        LowConf -->|No| UserPath
        UserPath -->|Sell Raw Waste| CalcEst --> MinCheck
        MinCheck -->|No| VirtualBin --> MinCheck
        MinCheck -->|Yes| ReqPickup
        UserPath -->|Make DIY Product| ListUpcycle --> Bargain
    end

    %% Agent Subgraph
    subgraph AGENT["AGENT DASHBOARD — Pickup & Godown"]
        FilterJobs["View Requests in Assigned Area & Allowed Days Only"]
        AcceptJob["Accept Pickup Request — Atomic Lock"]
        SpotVerify["At Doorstep: User Matches Vehicle No. → Agent Weighs on Scale"]
        UpdatePrice["Update Actual Weight & Final Price → Syncs to User Dashboard"]
        PayUser["Pay Cash to User → User Earns Leaf Coins"]
        GodownEntry["Move Waste to Godown & Click 'Accept to Godown Stock'"]

        FilterJobs --> AcceptJob --> SpotVerify --> UpdatePrice --> PayUser --> GodownEntry
    end

    %% Company Subgraph
    subgraph COMPANY["COMPANY DASHBOARD — Waste Buyers"]
        ViewStock["View ONLY Godown-Accepted Verified Stock"]
        BulkSelect["Select Multiple Users' Collected Waste by Category"]
        BulkBuy["Single Bulk Purchase Order & Settlement"]

        ViewStock --> BulkSelect --> BulkBuy
    end

    %% Inter-Dashboard Routing
    DashboardRouter -->|Admin| AdminVerify
    DashboardRouter -->|User| ScanWaste
    DashboardRouter -->|Agent| FilterJobs
    DashboardRouter -->|Company| ViewStock

    %% Cross-Role Workflows
    ReqPickup --> FilterJobs
    PayUser --> RateAgent
    PayUser --> LeafWallet
    GodownEntry -->|Verified Stock Visible| ViewStock
```

> An interactive vector version is available at [docs/workflow-diagram.svg](docs/workflow-diagram.svg).

---

## Core Connected Roles

| Role | Interface & Controls |
| :--- | :--- |
| **Platform Admin** | Master **Maintenance Mode switchboard**, KYC document verification desk (Aadhaar/GST/CIN), Agent **Vehicle Photo vs License Plate matching**, dynamic **Weight-Tier Pricing Slab engine**, and dispute resolution. |
| **Households (Sellers)** | **AI Waste Scanner** with YOLOv8 & Google Vision inference, instant DIY upcycle suggestions, **Upcycled P2P Store** with price negotiation (bargain), **Virtual Bin** with minimum pickup threshold rule, doorstep vehicle verification, and **Leaf Coin rewards**. |
| **Pickup Agents** | Geographic zone (Pincode) & schedule (allowed days) filtering, pickup acceptance with **atomic locking**, doorstep **physical scale spot weighing & price revision**, cash payout, and **Godown Stock Acceptance gate**. |
| **Buyer Companies** | B2B verified feed (only godown-accepted inventory), **multi-household bulk lot pooling**, single checkout with automated manifests (`EV-MANIFEST-XXXX`), and ESG carbon offset impact calculation. |

---

## Key Platform Features & Workflows

### 1. Adaptive 2-Step Sign-In & Security Center
- **Step 1:** Enter Username or 10-digit Indian Mobile (`+91`).
- **Step 2 (Adaptive Route):** Mobile triggers instant 6-digit SMS OTP; Username prompts for password.
- **Step 3 (Optional 2FA):** Support for Google Authenticator (TOTP) and secondary Email OTP verification.
- **Mandatory KYC Onboarding:** Collects Aadhaar/Voter ID (Households), RC book & live Vehicle Photo (Agents), and GSTIN / Udyam registration (Recyclers).
- **Mandatory Legal Consent:** Strict checkbox validation for Terms & Conditions, Privacy Policy, and transparent data usage disclosure.

### 2. AI Waste Scanner & Dual Selling Paths
- **YOLOv8 Computer Vision Simulation:** Categorizes PET plastic bottles, cardboard, aluminum cans, copper wires, e-waste, glass, and mixed non-recyclables with confidence scoring.
- **AI DIY / Upcycle Engine:** Recommends creative crafts (self-watering planters, desk organizers, decorative lanterns) for identified materials.
- **Dual Selling Paths:**
  - **Option A (Upcycled P2P Store):** Craft the waste into a value-added product and list it for sale with real-time peer price negotiation (bargain).
  - **Option B (Raw Waste Virtual Bin):** Input estimated quantity, compute value using weight-tier slabs, and add to bin.
- **Physical Scale Disclaimer:** Prominently notifies users that AI price is an estimate and final payout is governed strictly by the agent's certified physical scale.

### 3. Virtual Bin & Minimum Pickup Threshold
- Enforces an Admin-configured minimum threshold (e.g., minimum **₹100** or **3 kg**).
- **Pickup Request Button is locked** with an interactive visual progress bar until the threshold is satisfied.

### 4. Doorstep Matching & Spot Weighing
- When an agent is assigned, the user dashboard displays the agent's photo, phone number, rating, verified **Vehicle Number**, and **Vehicle Photo**.
- Upon arrival, users physically match the vehicle and driver before handing over waste.
- Agent enters exact physical scale weight, which triggers a **real-time recalculation of final cash payout** via weight-tier slabs.

### 5. Godown Inventory Gate (Critical B2B Safety)
- Agents transport waste to the central godown and click**"Accept to Godown Stock"**.
- Waste is **completely invisible to buyer companies** until godown verification is executed.

### 6. Trust & 12-Hour Exclusive Rating Window
- Once a pickup completes, the Rating & Review window unlocks for **exactly 12 hours**. Only users who had an actual transaction with that agent can submit reviews.
- Users can flag weight tampering or misconduct via the **Report Agent** desk.

### 7. Leaf Coin Gamification
- Users earn Leaf Coins proportional to verified weight recycled (10 coins per kg).
- Referral bonus credits 100 coins to both friends on first verified pickup.
- Redeem coins for **direct UPI cash** or **partner eco-vouchers**.

### 8. Maintenance Mode Switchboard
- Admin can toggle **Platform Maintenance Mode** globally or per role with custom downtime notices and estimated recovery times, while retaining uninterrupted admin access.

---

## Database Schema (Supabase / Postgres)

The backend runs on Supabase (PostgreSQL 17) with the following relational schema:
- `platform_settings`: Maintenance mode status, roles, notice, thresholds, and coin exchange rates.
- `profiles`: Unified user profiles (user, agent, company, admin) with KYC fields and 2FA credentials.
- `agent_details`: Vehicle numbers, photos, assigned pincodes, allowed days, and star ratings.
- `company_details`: Legal company names, GST numbers, and material categories.
- `waste_categories`: Material definitions, base rates, recyclability flags, and DIY suggestions.
- `weight_pricing_slabs`: Dynamic tier-based rates per kg (e.g. 1-5 kg, 5-20 kg, 20+ kg).
- `virtual_bin_items`: Household uncollected waste items with AI confidence metrics.
- `pickup_requests`: Doorstep collection lifecycle states (`requested`  `agent_assigned`  `at_doorstep`  `spot_weighed`  `completed`).
- `godown_inventory`: Warehouse stock items guarded by `pending_acceptance` and `godown_accepted` gates.
- `bulk_orders`: B2B procurement lots with automated manifest identifiers and ESG carbon offset calculations.
- `marketplace_products` & `bargain_offers`: Peer-to-peer upcycled craft listings and interactive bargaining.
- `agent_reviews` & `agent_reports`: 12-hour verified rating window and misconduct reporting.
- `leaf_coin_transactions`: Ledger of rewards, referrals, and redemptions.

---

## Tech Stack

- **UI Framework:** Android Jetpack Compose (Kotlin 2.0.21, Compose Compiler, Material 3)
- **Theme:** Google Stitch inspired modern Dark & Light eco-canvas (`#0A0F1D`, Emerald `#10B981`, Leaf Gold `#F59E0B`)
- **Networking & API:** Ktor CIO Client with Kotlinx Serialization
- **Image Pipeline:** Coil Compose
- **Camera:** Android CameraX (Core, Camera2, Lifecycle, View)
- **Backend / Database:** Supabase PostgREST & Auth
- **CI/CD:** GitHub Actions with automated APK build and release dispatch

---

## Building & Running

### Prerequisites
- JDK 21 (Temurin / OpenJDK)
- Android SDK (API Level 35, Build Tools 35.0.0)

### Local Build
```bash
# Clone the repository
git clone https://github.com/nadeemmhdm/Eco-Vision.git
cd Eco-Vision

# Grant execute permissions
chmod +x gradlew

# Build the Debug APK
./gradlew assembleDebug

# Output APK path:
# app/build/outputs/apk/debug/app-debug.apk
```

### GitHub Actions CI/CD
Every push to `main` or release tag triggers `.github/workflows/android-build.yml`:
1. Sets up JDK 21 and Android SDK.
2. Runs `./gradlew assembleDebug`.
3. Uploads `app-debug.apk` as a build artifact.
4. Publishes a GitHub Release automatically with the release APK attached!

---

## Team
- **Team Alif:** Abshir · Afra · Nadeem · Yaseen

---

## License
This project is licensed under the Apache 2.0 License.
