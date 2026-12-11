# JeepSync — PUJ Fare Calculation & Boundary Management Platform

**Live Web App:** https://jeepsync-tanauan.netlify.app/welcome.html

**JeepSync** is a Public Utility Jeepney (PUJ) fare calculation and boundary-based management platform built for the **Tanauan–Lipa** route in Batangas, Philippines. It is available both as an offline-capable Progressive Web App (PWA) and a standalone Windows desktop application.

## Target Users

- **Commuters** — Check the official Tanauan–Lipa fare matrix and calculate accurate regular or discounted fares.
- **Drivers** — Log passenger trips, track fare collections and daily operational expenses, and monitor net income against the daily boundary fee.
- **Jeepney Owners** — Review driver collections, trip logs, expenses, and daily boundary settlements.

## Key Features

- **Route Fare Matrix (`dashboard.html`)** — Complete Lipa → Tanauan and Tanauan → Lipa fare tables (0–17 km) for Regular and discounted (Student, Senior Citizen, PWD) passengers.
- **Fare Calculator (`fare-calculator.html`)** — Instant fare computation between any two stops by passenger category.
- **Trip Viewer (`trip-viewer.html`)** — Record passenger trips with auto-computed fares, totals, filtering, and sorting.
- **Expense Viewer (`expense-viewer.html`)** — Log daily operational expenses (fuel, maintenance, etc.) with CSV export.
- **Report Viewer (`report-viewer.html`)** — Daily summary of fare collections, discounts granted, expenses, configurable boundary fee, driver income, settlement status, and receipt view.
- **Role-Based Access & Offline PWA** — Supports Commuter, Driver, Owner, and Guest modes with an interactive app tour and local browser storage.

## Repository Structure

```text
├── JeepSync/          # Standalone Windows desktop application (Java + SQLite)
└── jeepsync-website/  # Web application / installable PWA (HTML, CSS, JS)
```
