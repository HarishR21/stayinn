package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import java.util.*;

final class CatalogRules {
    private CatalogRules() {}

    // National Portal of India, https://www.india.gov.in/directory/contact-directory/state-uts
    static final List<String> STATES=List.of(
        "Andaman and Nicobar Islands","Andhra Pradesh","Arunachal Pradesh","Assam","Bihar",
        "Chandigarh","Chhattisgarh","Dadra and Nagar Haveli and Daman and Diu","Delhi","Goa",
        "Gujarat","Haryana","Himachal Pradesh","Jammu and Kashmir","Jharkhand","Karnataka",
        "Kerala","Ladakh","Lakshadweep","Madhya Pradesh","Maharashtra","Manipur","Meghalaya",
        "Mizoram","Nagaland","Odisha","Puducherry","Punjab","Rajasthan","Sikkim","Tamil Nadu",
        "Telangana","Tripura","Uttar Pradesh","Uttarakhand","West Bengal");

    static String normalize(String value) {
        return value==null ? null : value.replaceAll("(?U)\\s+"," ").strip();
    }

    static String state(String value) {
        String cleaned=normalize(value);
        return STATES.stream().filter(s->s.equalsIgnoreCase(cleaned)).findFirst()
            .orElseThrow(CatalogRules::invalid);
    }

    static String direction(String search,int page,int size,String sort) {
        if (search.length()>100 || page<0 || !Set.of(10,25,50).contains(size)
                || !Set.of("name,asc","name,desc").contains(sort)) throw invalid();
        return sort.endsWith("desc") ? "desc" : "asc";
    }

    static AuthFailure invalid() { return new AuthFailure(400,"VALIDATION_FAILED"); }
    static AuthFailure missing() { return new AuthFailure(404,"RESOURCE_NOT_FOUND"); }
    static AuthFailure stale() { return new AuthFailure(409,"CATALOG_STALE"); }

    // US03-03 supplies the dependency check under the same city lock as hotel approval.
    static void checkCityChange(boolean hasApprovedHotel) {
        if (hasApprovedHotel) throw new AuthFailure(409,"CITY_IN_USE");
    }
}
