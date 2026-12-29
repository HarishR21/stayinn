package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;

public record Listing(
    @NotBlank @Size(max=150) String name,
    @NotBlank @Size(max=3000) String description,
    @NotNull UUID cityId,
    @NotBlank @Size(max=500) String address,
    @NotNull @Pattern(regexp="[1-9][0-9]{5}") String pin,
    @NotNull @Pattern(regexp="[0-9]{10}") String phone,
    @NotBlank @Email @Size(max=254) String email,
    @NotBlank String zone,
    @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
    @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
    @NotNull List<@NotNull UUID> amenities,
    @NotEmpty @Size(max=10) List<@NotBlank String> images,
    @NotEmpty List<@Valid @NotNull UnitType> types
) {
    public Listing {
        name=CatalogRules.normalize(name);
        if (zone==null) zone="Asia/Kolkata";
    }

    public record RoomNumber(@NotBlank @Size(max=40) @Pattern(regexp="[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*") String number,
                             @Size(max=40) String floor) {
        public RoomNumber { if (number!=null) number=number.strip(); }
    }

    public record UnitType(@NotBlank @Size(max=120) String name,@NotBlank @Size(max=3000) String description,
                           @NotNull @Pattern(regexp="[0-9]{1,13}(?:[.][0-9]{1,2})?") String price,
                           @Positive int occupancy,@NotNull @PositiveOrZero Integer adults,
                           @NotNull @PositiveOrZero Integer children,@NotNull List<@NotNull UUID> amenities,
                           @NotNull @Size(max=5) List<@NotBlank String> images,
                           @NotEmpty List<@NotNull @Valid RoomNumber> rooms) {
        public UnitType { name=CatalogRules.normalize(name); }

        public boolean fits(int adultCount,int childCount) {
            return adultCount>=0 && childCount>=0 && adultCount<=adults && childCount<=children
                && (long)adultCount+childCount<=occupancy;
        }

        UnitType withImages(Function<String,String> resolve) {
            return new UnitType(name,description,price,occupancy,adults,children,amenities,
                images.stream().map(resolve).toList(),rooms);
        }
    }

    Listing withImages(Function<String,String> resolve) {
        return new Listing(name,description,cityId,address,pin,phone,email,zone,latitude,longitude,amenities,
            images.stream().map(resolve).toList(),types.stream().map(t->t.withImages(resolve)).toList());
    }

    public void check() {
        if (!ZoneId.getAvailableZoneIds().contains(zone) || (latitude==null)!=(longitude==null))
            throw CatalogRules.invalid();
        var names=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        var numbers=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        unique(amenities);
        for (var type:types) {
            unique(type.amenities());
            if (!names.add(type.name())) throw new AuthFailure(400,"TYPE_DUPLICATE");
            if (new BigDecimal(type.price()).signum()<=0 || type.adults()>type.occupancy()
                || type.children()>type.occupancy() || (type.adults()==0 && type.children()==0))
                throw new AuthFailure(400,"ROOM_LIMITS");
            for (var room:type.rooms()) {
                if (!numbers.add(room.number())) throw new AuthFailure(400,"NUMBER_DUPLICATE");
            }
        }
    }

    private static void unique(List<UUID> values) {
        if (new HashSet<>(values).size()!=values.size()) throw CatalogRules.invalid();
    }
}
