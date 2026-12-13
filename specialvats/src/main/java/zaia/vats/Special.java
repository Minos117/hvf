package zaia.vats;

public enum Special {
    STRENGTH, PERCEPTION, ENDURANCE, CHARISMA, INTELLIGENCE, AGILITY, LUCK;

    public String key() { return "specialvats.stat." + name().toLowerCase(); }
    public String descKey() { return key() + ".desc"; }
    public char letter() { return name().charAt(0); }
}
