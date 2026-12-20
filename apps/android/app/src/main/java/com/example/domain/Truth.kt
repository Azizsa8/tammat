package com.example.domain

enum class TruthLevel(val wireName: String) {
  REPORTED("reported"),
  SUGGESTED("suggested"),
  VERIFIED("verified"),
  REVIEWED("reviewed"),
  OFFICIAL("official"),
}
