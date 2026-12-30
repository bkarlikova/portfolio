rootProject.name = "exploding-kittens"

// Every module depends on core; core depends on nothing.
include("core", "base-game", "bots", "network", "app")
