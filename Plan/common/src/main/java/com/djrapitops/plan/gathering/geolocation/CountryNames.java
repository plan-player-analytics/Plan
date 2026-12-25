/*
 *  This file is part of Player Analytics (Plan).
 *
 *  Plan is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License v3 as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  Plan is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License
 *  along with Plan. If not, see <https://www.gnu.org/licenses/>.
 */
package com.djrapitops.plan.gathering.geolocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Maps ISO 3166 country codes to the English country names used by the GeoLite2 database.
 * <p>
 * IP2Location uses slightly different country names for some countries, for example
 * "United States of America" instead of "United States". Mapping by country code keeps
 * stored geolocation data and the country names in geocodes.json consistent when the
 * geolocation provider is changed.
 *
 */
final class CountryNames {

    private static final Map<String, String> NAMES_BY_CODE = createNamesByCode();

    private CountryNames() {
        // Utility class
    }

    /**
     * Gets the country name used by Plan for a country code.
     *
     * @param countryCode ISO 3166 alpha-2 country code
     * @param fallback    Name to use if the country code is not known, can be null
     * @return Country name, or the fallback if the code is not mapped
     */
    static String getCountryName(String countryCode, String fallback) {
        if (countryCode == null) {
            return fallback;
        }
        return NAMES_BY_CODE.getOrDefault(countryCode.toUpperCase(Locale.ROOT), fallback);
    }

    private static Map<String, String> createNamesByCode() {
        Map<String, String> names = new HashMap<>();
        names.put("AD", "Andorra");
        names.put("AE", "United Arab Emirates");
        names.put("AF", "Afghanistan");
        names.put("AG", "Antigua and Barbuda");
        names.put("AI", "Anguilla");
        names.put("AL", "Albania");
        names.put("AM", "Armenia");
        names.put("AO", "Angola");
        names.put("AQ", "Antarctica");
        names.put("AR", "Argentina");
        names.put("AS", "American Samoa");
        names.put("AT", "Austria");
        names.put("AU", "Australia");
        names.put("AW", "Aruba");
        names.put("AX", "\u00c5land Islands");
        names.put("AZ", "Azerbaijan");
        names.put("BA", "Bosnia and Herzegovina");
        names.put("BB", "Barbados");
        names.put("BD", "Bangladesh");
        names.put("BE", "Belgium");
        names.put("BF", "Burkina Faso");
        names.put("BG", "Bulgaria");
        names.put("BH", "Bahrain");
        names.put("BI", "Burundi");
        names.put("BJ", "Benin");
        names.put("BL", "Saint Barth\u00e9lemy");
        names.put("BM", "Bermuda");
        names.put("BN", "Brunei");
        names.put("BO", "Bolivia");
        names.put("BQ", "Bonaire, Sint Eustatius and Saba");
        names.put("BR", "Brazil");
        names.put("BS", "Bahamas");
        names.put("BT", "Bhutan");
        names.put("BV", "Bouvet Island");
        names.put("BW", "Botswana");
        names.put("BY", "Belarus");
        names.put("BZ", "Belize");
        names.put("CA", "Canada");
        names.put("CD", "Congo (DRC)");
        names.put("CF", "Central African Republic");
        names.put("CG", "Congo Republic");
        names.put("CH", "Switzerland");
        names.put("CI", "Ivory Coast");
        names.put("CK", "Cook Islands");
        names.put("CL", "Chile");
        names.put("CM", "Cameroon");
        names.put("CN", "China");
        names.put("CO", "Colombia");
        names.put("CR", "Costa Rica");
        names.put("CU", "Cuba");
        names.put("CV", "Cabo Verde");
        names.put("CW", "Cura\u00e7ao");
        names.put("CY", "Cyprus");
        names.put("CZ", "Czechia");
        names.put("DE", "Germany");
        names.put("DJ", "Djibouti");
        names.put("DK", "Denmark");
        names.put("DM", "Dominica");
        names.put("DO", "Dominican Republic");
        names.put("DZ", "Algeria");
        names.put("EC", "Ecuador");
        names.put("EE", "Estonia");
        names.put("EG", "Egypt");
        names.put("ER", "Eritrea");
        names.put("ES", "Spain");
        names.put("ET", "Ethiopia");
        names.put("FI", "Finland");
        names.put("FJ", "Fiji");
        names.put("FK", "Falkland Islands");
        names.put("FM", "Federated States of Micronesia");
        names.put("FO", "Faroe Islands");
        names.put("FR", "France");
        names.put("GA", "Gabon");
        names.put("GB", "United Kingdom");
        names.put("GD", "Grenada");
        names.put("GE", "Georgia");
        names.put("GF", "French Guiana");
        names.put("GG", "Guernsey");
        names.put("GH", "Ghana");
        names.put("GI", "Gibraltar");
        names.put("GL", "Greenland");
        names.put("GM", "Gambia");
        names.put("GN", "Guinea");
        names.put("GP", "Guadeloupe");
        names.put("GQ", "Equatorial Guinea");
        names.put("GR", "Greece");
        names.put("GS", "South Georgia and the South Sandwich Islands");
        names.put("GT", "Guatemala");
        names.put("GU", "Guam");
        names.put("GW", "Guinea-Bissau");
        names.put("GY", "Guyana");
        names.put("HK", "Hong Kong");
        names.put("HM", "Heard and McDonald Islands");
        names.put("HN", "Honduras");
        names.put("HR", "Croatia");
        names.put("HT", "Haiti");
        names.put("HU", "Hungary");
        names.put("ID", "Indonesia");
        names.put("IE", "Ireland");
        names.put("IL", "Israel");
        names.put("IM", "Isle of Man");
        names.put("IN", "India");
        names.put("IO", "British Indian Ocean Territory");
        names.put("IQ", "Iraq");
        names.put("IR", "Iran");
        names.put("IS", "Iceland");
        names.put("IT", "Italy");
        names.put("JE", "Jersey");
        names.put("JM", "Jamaica");
        names.put("JO", "Jordan");
        names.put("JP", "Japan");
        names.put("KE", "Kenya");
        names.put("KG", "Kyrgyzstan");
        names.put("KH", "Cambodia");
        names.put("KI", "Kiribati");
        names.put("KM", "Comoros");
        names.put("KN", "Saint Kitts and Nevis");
        names.put("KP", "North Korea");
        names.put("KR", "South Korea");
        names.put("KW", "Kuwait");
        names.put("KY", "Cayman Islands");
        names.put("KZ", "Kazakhstan");
        names.put("LA", "Laos");
        names.put("LB", "Lebanon");
        names.put("LC", "Saint Lucia");
        names.put("LI", "Liechtenstein");
        names.put("LK", "Sri Lanka");
        names.put("LR", "Liberia");
        names.put("LS", "Lesotho");
        names.put("LT", "Lithuania");
        names.put("LU", "Luxembourg");
        names.put("LV", "Latvia");
        names.put("LY", "Libya");
        names.put("MA", "Morocco");
        names.put("MC", "Monaco");
        names.put("MD", "Moldova");
        names.put("ME", "Montenegro");
        names.put("MF", "Saint Martin");
        names.put("MG", "Madagascar");
        names.put("MH", "Marshall Islands");
        names.put("MK", "North Macedonia");
        names.put("ML", "Mali");
        names.put("MM", "Myanmar");
        names.put("MN", "Mongolia");
        names.put("MO", "Macao");
        names.put("MP", "Northern Mariana Islands");
        names.put("MQ", "Martinique");
        names.put("MR", "Mauritania");
        names.put("MS", "Montserrat");
        names.put("MT", "Malta");
        names.put("MU", "Mauritius");
        names.put("MV", "Maldives");
        names.put("MW", "Malawi");
        names.put("MX", "Mexico");
        names.put("MY", "Malaysia");
        names.put("MZ", "Mozambique");
        names.put("NA", "Namibia");
        names.put("NC", "New Caledonia");
        names.put("NE", "Niger");
        names.put("NF", "Norfolk Island");
        names.put("NG", "Nigeria");
        names.put("NI", "Nicaragua");
        names.put("NL", "The Netherlands");
        names.put("NO", "Norway");
        names.put("NP", "Nepal");
        names.put("NR", "Nauru");
        names.put("NU", "Niue");
        names.put("NZ", "New Zealand");
        names.put("OM", "Oman");
        names.put("PA", "Panama");
        names.put("PE", "Peru");
        names.put("PF", "French Polynesia");
        names.put("PG", "Papua New Guinea");
        names.put("PH", "Philippines");
        names.put("PK", "Pakistan");
        names.put("PL", "Poland");
        names.put("PM", "Saint Pierre and Miquelon");
        names.put("PN", "Pitcairn Islands");
        names.put("PR", "Puerto Rico");
        names.put("PS", "Palestine");
        names.put("PT", "Portugal");
        names.put("PW", "Palau");
        names.put("PY", "Paraguay");
        names.put("QA", "Qatar");
        names.put("RE", "R\u00e9union");
        names.put("RO", "Romania");
        names.put("RS", "Serbia");
        names.put("RU", "Russia");
        names.put("RW", "Rwanda");
        names.put("SA", "Saudi Arabia");
        names.put("SB", "Solomon Islands");
        names.put("SC", "Seychelles");
        names.put("SD", "Sudan");
        names.put("SE", "Sweden");
        names.put("SG", "Singapore");
        names.put("SH", "St. Helena");
        names.put("SI", "Slovenia");
        names.put("SJ", "Svalbard and Jan Mayen");
        names.put("SK", "Slovakia");
        names.put("SL", "Sierra Leone");
        names.put("SM", "San Marino");
        names.put("SN", "Senegal");
        names.put("SO", "Somalia");
        names.put("SR", "Suriname");
        names.put("SS", "South Sudan");
        names.put("ST", "S\u00e3o Tom\u00e9 and Pr\u00edncipe");
        names.put("SV", "El Salvador");
        names.put("SX", "Sint Maarten");
        names.put("SY", "Syria");
        names.put("SZ", "Eswatini");
        names.put("TC", "Turks and Caicos Islands");
        names.put("TD", "Chad");
        names.put("TG", "Togo");
        names.put("TH", "Thailand");
        names.put("TJ", "Tajikistan");
        names.put("TK", "Tokelau");
        names.put("TL", "Timor-Leste");
        names.put("TM", "Turkmenistan");
        names.put("TN", "Tunisia");
        names.put("TO", "Tonga");
        names.put("TR", "T\u00fcrkiye");
        names.put("TT", "Trinidad and Tobago");
        names.put("TV", "Tuvalu");
        names.put("TW", "Taiwan");
        names.put("TZ", "Tanzania");
        names.put("UA", "Ukraine");
        names.put("UG", "Uganda");
        names.put("UM", "United States Minor Outlying Islands");
        names.put("US", "United States");
        names.put("UY", "Uruguay");
        names.put("UZ", "Uzbekistan");
        names.put("VA", "Vatican City");
        names.put("VC", "Saint Vincent and the Grenadines");
        names.put("VE", "Venezuela");
        names.put("VG", "British Virgin Islands");
        names.put("VI", "U.S. Virgin Islands");
        names.put("VN", "Vietnam");
        names.put("VU", "Vanuatu");
        names.put("WF", "Wallis and Futuna");
        names.put("WS", "Samoa");
        names.put("XK", "Kosovo");
        names.put("YE", "Yemen");
        names.put("YT", "Mayotte");
        names.put("ZA", "South Africa");
        names.put("ZM", "Zambia");
        names.put("ZW", "Zimbabwe");
        return names;
    }
}
