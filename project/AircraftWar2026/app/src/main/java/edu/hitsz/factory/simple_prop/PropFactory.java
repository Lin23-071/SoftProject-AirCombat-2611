package edu.hitsz.factory.simple_prop;

import edu.hitsz.prop.*;

// 职责：简单工厂：把掉落类型字符串转换成具体道具对象，调用方无需逐个 new 道具子类。
public class PropFactory {

    // 按掉落类型创建对应道具，并统一提供初始位置及下落速度；未知类型直接报错。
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