package edu.hitsz.application;

public class GameFactory {

    public static BaseGame createGame(String difficulty) {
        switch (difficulty) {
            case "easy":
                return new EasyGame(difficulty);
            case "hard":
                return new HardGame(difficulty);
            case "normal":
            default:
                return new NormalGame(difficulty);
        }
    }
}