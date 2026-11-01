package com.floodrescue.rescue.dto;

/**
 * REST transfer object representing a topological node on the shared Operations Map canvas.
 * Encapsulates distinct visual shape, category, coordinates, and operational state.
 */
public class WaterwayMapNodeDTO {

    private String id;
    private String label;
    private String code;
    private String type; // DEPOT, STAGING, ZONE, SHELTER
    private String shape; // SQUARE, DIAMOND, HEXAGON, SHIELD
    private int x;
    private int y;
    private String color;
    private String bgColor;
    private String status; // OPEN, CLOSED, FULL
    private Integer capacity;
    private Integer occupancy;

    public WaterwayMapNodeDTO() {
    }

    public WaterwayMapNodeDTO(String id, String label, String code, String type, String shape,
                              int x, int y, String color, String bgColor, String status,
                              Integer capacity, Integer occupancy) {
        this.id = id;
        this.label = label;
        this.code = code;
        this.type = type;
        this.shape = shape;
        this.x = x;
        this.y = y;
        this.color = color;
        this.bgColor = bgColor;
        this.status = status;
        this.capacity = capacity;
        this.occupancy = occupancy;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNodeId() {
        return id;
    }

    public void setNodeId(String nodeId) {
        this.id = nodeId;
    }

    public String getName() {
        return label;
    }

    public void setName(String name) {
        this.label = name;
    }

    public String getFillColor() {
        return color;
    }

    public void setFillColor(String fillColor) {
        this.color = fillColor;
    }

    public String getStrokeColor() {
        return bgColor;
    }

    public void setStrokeColor(String strokeColor) {
        this.bgColor = strokeColor;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getShape() {
        return shape;
    }

    public void setShape(String shape) {
        this.shape = shape;
    }

    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getBgColor() {
        return bgColor;
    }

    public void setBgColor(String bgColor) {
        this.bgColor = bgColor;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public Integer getOccupancy() {
        return occupancy;
    }

    public void setOccupancy(Integer occupancy) {
        this.occupancy = occupancy;
    }
}

