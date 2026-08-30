package model

enum Urgency (val rank: Int):
  case Low extends Urgency(1)
  case Medium extends Urgency(2)
  case High extends Urgency(3)