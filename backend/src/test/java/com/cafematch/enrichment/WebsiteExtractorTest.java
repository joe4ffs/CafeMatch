package com.cafematch.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.URI;

import com.cafematch.enrichment.WebsiteExtractor.Extraction;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class WebsiteExtractorTest {

    private static final URI PAGE = URI.create("https://northend.example/");
    private final WebsiteExtractor extractor = new WebsiteExtractor(JsonMapper.builder().build());

    @Test
    void structuredDataLogoAndMenuWin() {
        String html = """
                <html><head>
                  <link rel="icon" href="/favicon.ico">
                  <script type="application/ld+json">
                    {"@context":"https://schema.org","@graph":[
                      {"@type":"CafeOrCoffeeShop","name":"North End",
                       "logo":{"@type":"ImageObject","url":"https://northend.example/brand/logo.svg"},
                       "hasMenu":"https://northend.example/menu"}]}
                  </script>
                </head><body><header><img src="/img/header.png"></header></body></html>
                """;

        Extraction x = extractor.extract(html, PAGE);

        assertThat(x.logo().url()).isEqualTo("https://northend.example/brand/logo.svg");
        assertThat(x.logo().method()).isEqualTo("STRUCTURED_DATA");
        assertThat(x.menu().url()).isEqualTo("https://northend.example/menu");
        assertThat(x.menu().official()).isTrue();
        assertThat(x.menu().kind()).isEqualTo("PAGE");
    }

    @Test
    void fallsBackToHeaderLogoThenTouchIconThenFavicon() {
        String header = "<header><a class='brand'><img src='/logo.png' alt='Cafe logo'></a></header>";
        assertThat(extractor.extract(header, PAGE).logo())
                .satisfies(l -> {
                    assertThat(l.url()).isEqualTo("https://northend.example/logo.png");
                    assertThat(l.method()).isEqualTo("HEADER_IMAGE");
                });

        String icons = """
                <head><link rel="icon" href="/fav-16.png" sizes="16x16"><link rel="icon" href="/fav-192.png" sizes="192x192">
                <link rel="apple-touch-icon" href="/touch.png"></head>""";
        assertThat(extractor.extract(icons, PAGE).logo().method()).isEqualTo("TOUCH_ICON");

        String favicon = "<head><link rel='icon' href='/fav-16.png' sizes='16x16'><link rel='icon' href='/fav-192.png' sizes='192x192'></head>";
        assertThat(extractor.extract(favicon, PAGE).logo().url()).isEqualTo("https://northend.example/fav-192.png");
    }

    @Test
    void neverInventsALogo() {
        assertThat(extractor.extract("<html><body><p>Welcome</p><img src='/team.jpg'></body></html>", PAGE).logo()).isNull();
        // http-only images can't be shown safely in the app
        assertThat(extractor.extract("<header><img src='http://cdn.example/logo.png'></header>", PAGE).logo()).isNull();
    }

    @Test
    void findsMenuLinksAndClassifiesThem() {
        Extraction pdf = extractor.extract("<nav><a href='/files/Menu-2021.pdf'>Our Menu</a><a href='/about'>About</a></nav>", PAGE);
        assertThat(pdf.menu().kind()).isEqualTo("PDF");
        assertThat(pdf.menu().official()).isTrue();
        assertThat(pdf.menu().year()).isEqualTo(2021);
        assertThat(pdf.menu().possiblyOutdated()).isTrue();

        Extraction ordering = extractor.extract("<a href='https://www.foodpanda.com.bd/restaurant/x/north-end'>Menu</a>", PAGE);
        assertThat(ordering.menu().kind()).isEqualTo("ORDERING");
        assertThat(ordering.menu().official()).isFalse();

        Extraction image = extractor.extract("<a href='/uploads/drinks-menu.jpg'>Drinks</a>", PAGE);
        assertThat(image.menu().kind()).isEqualTo("IMAGE");

        assertThat(extractor.extract("<a href='/contact'>Contact us</a>", PAGE).menu()).isNull();
    }

    @Test
    void collectsSocialProfilesButNotShareButtons() {
        Extraction x = extractor.extract("""
                <footer>
                  <a href="https://www.facebook.com/northendbd">Facebook</a>
                  <a href="https://www.facebook.com/sharer/sharer.php?u=x">Share</a>
                  <a href="https://instagram.com/northendcoffee">Instagram</a>
                </footer>""", PAGE);

        assertThat(x.socials()).extracting(CafeEnrichment.Social::network).containsExactly("Facebook", "Instagram");
        assertThat(x.socials().getFirst().url()).isEqualTo("https://www.facebook.com/northendbd");
    }

    @Test
    void robotsRulesRespectLongestMatchAndOurAgent() {
        RobotsRules star = RobotsRules.parse("User-agent: *\nDisallow: /private\nAllow: /private/menu\n");
        assertThat(star.allows("/")).isTrue();
        assertThat(star.allows("/private/x")).isFalse();
        assertThat(star.allows("/private/menu")).isTrue();

        RobotsRules blocked = RobotsRules.parse("User-agent: CafeMatchBot\nDisallow: /\n\nUser-agent: *\nAllow: /\n");
        assertThat(blocked.allows("/")).isFalse();

        assertThat(RobotsRules.parse("User-agent: *\nDisallow:\n").allows("/")).isTrue();
    }

    @Test
    void skipsTrackingPixelsInTheHeader() {
        // Seen live on a Dhaka bakery site: a Facebook pixel inside <noscript> in the header.
        String html = """
                <header>
                  <noscript><img height="1" width="1" src="https://www.facebook.com/tr?id=1&ev=PageView&noscript=1"></noscript>
                  <img class="site-logo" src="/assets/bread-logo.png">
                </header>""";
        assertThat(extractor.extract(html, PAGE).logo().url()).isEqualTo("https://northend.example/assets/bread-logo.png");
    }

    @Test
    void orderingPlatformPageIsAThirdPartyMenuAndItsIconsAreNotTheCafesLogo() {
        URI platform = URI.create("https://eats.quicklyservices.com/BinniRestaurant");
        Extraction x = extractor.extract("<head><link rel='icon' href='https://storage.example/platform.png'></head>", platform);

        assertThat(x.logo()).isNull();
        assertThat(x.menu().kind()).isEqualTo("ORDERING");
        assertThat(x.menu().official()).isFalse();
        assertThat(x.menu().url()).isEqualTo(platform.toString());
    }

    @Test
    void refusesInternalAddresses() throws Exception {
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("127.0.0.1"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("10.1.2.3"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("192.168.0.10"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("169.254.169.254"))).isFalse(); // cloud metadata
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("100.64.0.1"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("::1"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("fd00::1"))).isFalse();
        assertThat(WebsiteFetcher.isPublic(InetAddress.getByName("8.8.8.8"))).isTrue();
    }

    @Test
    void findsTheCafesOwnPhotosMostDeliberateFirst() {
        Extraction x = extractor.extract("""
                <head>
                  <meta property="og:image" content="https://northend.example/img/storefront.jpg">
                  <script type="application/ld+json">
                    {"@type":"CafeOrCoffeeShop","logo":"https://northend.example/logo.png",
                     "image":["https://northend.example/img/interior.jpg","https://northend.example/logo.png"]}
                  </script>
                </head>
                <body>
                  <header><img src="/img/header-bg.jpg" width="1600"></header>
                  <img src="/img/latte.jpg" width="1200">
                  <img src="/img/thumb.jpg" width="120">
                  <img src="/img/icons/wifi.png" width="800">
                  <img src="/img/blur.jpg" data-srcset="/img/terrace-600.jpg 600w, /img/terrace-1400.jpg 1400w">
                  <img src="/img/unknown-size.jpg">
                  <img src="http://northend.example/img/insecure.jpg" width="1200">
                  <img src="https://www.facebook.com/tr?id=1" width="1200">
                </body>""", PAGE);

        assertThat(x.photos()).extracting(CafeEnrichment.Photo::url).containsExactly(
                "https://northend.example/img/interior.jpg",      // declared by the business
                "https://northend.example/img/storefront.jpg",    // its chosen share image
                "https://northend.example/img/latte.jpg",         // large page photo
                "https://northend.example/img/terrace-1400.jpg"); // largest srcset candidate
        assertThat(x.photos()).extracting(CafeEnrichment.Photo::method)
                .containsExactly("STRUCTURED_DATA", "SHARE_IMAGE", "PAGE_IMAGE", "PAGE_IMAGE");
        assertThat(x.photos()).allSatisfy(ph -> assertThat(ph.sourceUrl()).isEqualTo(PAGE.toString()));
    }

    @Test
    void takesNoPhotosFromOrderingPlatforms() {
        Extraction x = extractor.extract("<meta property='og:image' content='https://images.deliveryhero.io/x.jpg'>",
                URI.create("https://www.foodpanda.com.bd/restaurant/abc/some-cafe"));
        assertThat(x.photos()).isEmpty();
    }

    @Test
    void readsHeroPhotosSetAsCssBackgroundsButNotTexturesOrLocalhost() {
        Extraction x = extractor.extract("""
                <section style="background-image: url(https://northend.example/uploads/25.jpg)"></section>
                <div style="background:url('/img/pattern.png') repeat"></div>
                <div style='background-image:url(https://localhost:81/wp/uploads/home_bgd.jpg)'></div>
                <img src="https://192.168.1.4/uploads/inside.jpg" width="1200">
                <footer style="background-image:url(/img/footer.jpg)"></footer>""", PAGE);

        assertThat(x.photos()).extracting(CafeEnrichment.Photo::url)
                .containsExactly("https://northend.example/uploads/25.jpg");
    }

    @Test
    void ignoresAThemesDemoImageHostedByTheThemeVendor() {
        Extraction x = extractor.extract("""
                <meta property="og:image"
                      content="https://laurent.qodeinteractive.com/wp-content/themes/laurent/assets/img/open_graph.jpg">
                <img src="https://cdn.northend.example/hero/latte.jpg" width="1200">
                <img src="https://i0.wp.com/northend.example/uploads/terrace.jpg" width="1200">""", PAGE);

        assertThat(x.photos()).extracting(CafeEnrichment.Photo::url).containsExactly(
                "https://cdn.northend.example/hero/latte.jpg", "https://i0.wp.com/northend.example/uploads/terrace.jpg");
        assertThat(WebsiteExtractor.hostedByTheCafe("https://img.cafe.com.bd/a.jpg", "www.cafe.com.bd")).isTrue();
        assertThat(WebsiteExtractor.hostedByTheCafe("https://other.com.bd/a.jpg", "cafe.com.bd")).isFalse();
    }
}
