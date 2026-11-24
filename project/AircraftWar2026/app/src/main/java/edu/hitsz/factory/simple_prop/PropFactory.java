package edu.hitsz.factory.simple_prop;

import edu.hitsz.prop.*;

public class PropFactory {

    public static BaseProp createProp(String type, int locationX, int locationY) {
        int speedX = 0;
        int speedY = 5;

        switch (type) {
            case "blood":
                return new BloodProp(locationX, locationY, speedX, speedY);
            case "fire":
                return new FireProp(locationX, locationY, speedX, speedY);
            case "superfire":
                return new SuperFireProp(locationX, locationY, speedX, speedY);
            case "bomb":
                return new BombProp(locationX, locationY, speedX, speedY);
            case "freeze":
                return new FreezeProp(locationX, locationY, speedX, speedY);
            default:
                throw new IllegalArgumentException("未知道具类型: " + type);
        }
    }
}