package edu.saranathan.pathmate.service;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ScraperService {

    private static final long CACHE_TTL_MS = 3600_000L;
    private final ConcurrentHashMap<String, CachedPage> pageCache = new ConcurrentHashMap<>();

    private static final Map<String, String> URL_STUBS = Map.of(
            "https://saranathan.ac.in/placement.php", """
                    === SARANATHAN COLLEGE PLACEMENTS ===
                    Saranathan College of Engineering has an excellent placement record, with over 90% of eligible students placed.
                    Top recruiting companies include TCS, Cognizant, Infosys, Zoho, Kaar Technologies, Wipro, and Tech Mahindra.
                    Average package: 4.5 LPA; Highest package: 12 LPA. T&P Cell contact: tp@saranathan.ac.in.
                    """,
            "https://saranathan.ac.in/admission.php", """
                    === SARANATHAN COLLEGE ADMISSIONS & FEES ===
                    Undergraduate programs: CSE, ECE, EEE, IT, AI&DS, CSBS, Mechanical, Civil.
                    Admission via TNEA Single Window Counseling or Management Quota.
                    Contact: admission@saranathan.ac.in | Phone: 8489915204.
                    """,
            "https://saranathan.ac.in/facilities.php", """
                    === SARANATHAN COLLEGE CAMPUS FACILITIES ===
                    Central Library (KS Block, 55,000+ volumes, 8:30 AM - 6:00 PM), Hostels (Boys & Girls), Canteen, 30+ College Buses, Sports Courts & Gym.
                    """,
            "https://saranathan.ac.in/index.php", """
                    === ABOUT SARANATHAN COLLEGE OF ENGINEERING ===
                    Established in 1998, affiliated to Anna University, Chennai, and approved by AICTE.
                    Located at Venkateswara Nagar, Panjappur, Tiruchirappalli - 620012.
                    Principal: Dr. D. Valavan | Email: principal@saranathan.ac.in | Phone: 8489915204.
                    """
    );

    public String getRelevantUrl(String query) {
        String q = query == null ? "" : query.toLowerCase();
        if (q.contains("placement") || q.contains("recruit") || q.contains("job") || q.contains("career")) {
            return "https://saranathan.ac.in/placement.php";
        }
        if (q.contains("admission") || q.contains("fee") || q.contains("join") || q.contains("department")) {
            return "https://saranathan.ac.in/admission.php";
        }
        if (q.contains("library") || q.contains("sports") || q.contains("hostel") || q.contains("canteen") || q.contains("bus")) {
            return "https://saranathan.ac.in/facilities.php";
        }
        return "https://saranathan.ac.in/index.php";
    }

    public String fetchWebsiteContent(String url) {
        long now = System.currentTimeMillis();
        CachedPage cached = pageCache.get(url);
        if (cached != null && (now - cached.timestampMs()) < CACHE_TTL_MS) {
            return cached.text();
        }

        try {
            String text = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 PathMateCrawler/1.0")
                    .timeout(4500)
                    .get()
                    .text();
            if (text.length() > 6000) {
                text = text.substring(0, 6000);
            }
            pageCache.put(url, new CachedPage(text, now));
            return text;
        } catch (Exception e) {
            if (cached != null) return cached.text();
            return URL_STUBS.getOrDefault(url, URL_STUBS.get("https://saranathan.ac.in/index.php"));
        }
    }

    private record CachedPage(String text, long timestampMs) {}
}
