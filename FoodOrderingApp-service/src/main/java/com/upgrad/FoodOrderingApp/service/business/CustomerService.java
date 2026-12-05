package com.upgrad.FoodOrderingApp.service.business;

import com.upgrad.FoodOrderingApp.service.common.AppConstants;
import com.upgrad.FoodOrderingApp.service.common.UnexpectedException;
import com.upgrad.FoodOrderingApp.service.dao.CustomerDao;
import com.upgrad.FoodOrderingApp.service.entity.CustomerAuthEntity;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import com.upgrad.FoodOrderingApp.service.exception.AuthenticationFailedException;
import com.upgrad.FoodOrderingApp.service.exception.AuthorizationFailedException;
import com.upgrad.FoodOrderingApp.service.exception.SignUpRestrictedException;
import com.upgrad.FoodOrderingApp.service.exception.UpdateCustomerException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

import static com.upgrad.FoodOrderingApp.service.common.GenericErrorCode.*;

@Service
public class CustomerService {

    private static final Logger logger = LoggerFactory.getLogger(CustomerService.class);

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private PasswordCryptographyProvider passwordCryptographyProvider;

    @Value("${google.client-id}")
    private String googleClientId;

    @Value("${facebook.app-id:}")
    private String facebookAppId;

    @Value("${facebook.app-secret:}")
    private String facebookAppSecret;

    @Value("${apple.client-id:}")
    private String appleClientId;

    @Value("${apple.team-id:}")
    private String appleTeamId;

    @Value("${apple.key-id:}")
    private String appleKeyId;

    /**
     * Method takes CustomerEntity and stores it on the database
     *
     * @param customerEntity New CustomerEntity
     * @return Saved Customer Entity
     * @throws SignUpRestrictedException on invalid email/contact/password on the input customer entity
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerEntity saveCustomer(final CustomerEntity customerEntity) throws SignUpRestrictedException {
        // Check if Email is Valid (right format)
        if (!isValidEmail(customerEntity.getEmail())) {
            throw new SignUpRestrictedException(SGR_002.getCode(), SGR_002.getDefaultMessage());
        }

        // Check if Contact Is Valid
        if (!isValidContactNumber(customerEntity.getContactNumber())) {
            throw new SignUpRestrictedException(SGR_003.getCode(), SGR_003.getDefaultMessage());
        }

        // Check is password is valid and meets minimum strength requirements
        if (!isStrongPassword(customerEntity.getPassword())) {
            throw new SignUpRestrictedException(SGR_004.getCode(), SGR_004.getDefaultMessage());
        }

        // Encrypt customer password
        final String[] encryptedText = passwordCryptographyProvider.encrypt(customerEntity.getPassword());
        customerEntity.setSalt(encryptedText[0]);
        customerEntity.setPassword(encryptedText[1]);

        if (!customerDao.adminExists()) {
            customerEntity.setRole("ADMIN");
        }

        try {
            // Store customer on the database
            return customerDao.saveCustomer(customerEntity);
        } catch (DataIntegrityViolationException dataIntegrityViolationException) {
            if (dataIntegrityViolationException.getCause() instanceof ConstraintViolationException) {
                String constraintName = ((ConstraintViolationException) dataIntegrityViolationException.getCause()).getConstraintName();

                if (StringUtils.containsIgnoreCase(constraintName, "customer_contact_number_key")) {
                    throw new SignUpRestrictedException(SGR_001.getCode(), SGR_001.getDefaultMessage());
                } else if (StringUtils.containsIgnoreCase(constraintName, "customer_email_unique")) {
                    throw new SignUpRestrictedException("SGR-006", "Email already registered");
                } else {
                    throw new UnexpectedException(GEN_001, dataIntegrityViolationException);
                }
            } else {
                throw new UnexpectedException(GEN_001, dataIntegrityViolationException);
            }
        } catch (Exception exception) {
            throw new UnexpectedException(GEN_001, exception);
        }
    }

    /**
     * Method takes customer's login information and generates & stores customer's authentication
     *
     * @param contactNumber Customer's contact number
     * @param password      Customer's password
     * @return CustomerAuthEntity (with access token)
     * @throws AuthenticationFailedException on invalid/incorrect credentials
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerAuthEntity authenticate(final String username, final String password) throws AuthenticationFailedException {

        final CustomerEntity customerEntity;
        if (username.contains("@")) {
            customerEntity = customerDao.getCustomerByEmail(username);
        } else {
            customerEntity = getCustomerByContactNumber(username);
        }

        if (customerEntity == null) {
            throw new AuthenticationFailedException(ATH_001.getCode(), ATH_001.getDefaultMessage());
        }

        // Encrypt input password
        final String encryptedPassword = PasswordCryptographyProvider.encrypt(password, customerEntity.getSalt());

        // Check encrypted password with the password stored on the database (also encrypted)
        if (encryptedPassword != null && encryptedPassword.equals(customerEntity.getPassword())) {

            // Generate acccess token for customer (JWT)
            final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(encryptedPassword);
            final CustomerAuthEntity customerAuthEntity = new CustomerAuthEntity();
            customerAuthEntity.setCustomer(customerEntity);
            customerAuthEntity.setUuid(UUID.randomUUID().toString());
            final ZonedDateTime loginAt = ZonedDateTime.now();
            final ZonedDateTime expiresAt = loginAt.plusHours(AppConstants.EIGHT_8);
            customerAuthEntity.setLoginAt(loginAt.toLocalDateTime());
            customerAuthEntity.setExpiresAt(expiresAt.toLocalDateTime());
            customerAuthEntity.setAccessToken(jwtTokenProvider.generateToken(customerEntity.getUuid(), loginAt, expiresAt));
            return customerDao.saveCustomerAuthentication(customerAuthEntity);

        }
        // Supplied password and stored password don't match
        else {
            throw new AuthenticationFailedException(ATH_002.getCode(), ATH_002.getDefaultMessage());
        }
    }

    /**
     * Method takes customer's access token and invalidates it
     *
     * @param accessToken Customer's access token
     * @return CustomerAuthEntity with invalidated customer authentication
     * @throws AuthorizationFailedException on incorrect/invalid access token
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerAuthEntity logout(final String accessToken) throws AuthorizationFailedException {
        final CustomerAuthEntity customerAuthEntity = getCustomerAuthenticationByAccessToken(accessToken);
        customerAuthEntity.setLogoutAt(LocalDateTime.now());
        return customerDao.saveCustomerAuthentication(customerAuthEntity);
    }

    /**
     * Method takes customer's access token and fetches his details
     *
     * @param accessToken Customer's accessToken
     * @return CustomerAuthEntity with customer's authentication information
     * @throws AuthorizationFailedException
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerEntity getCustomer(final String accessToken) throws AuthorizationFailedException {
        final CustomerAuthEntity customerAuthEntity = getCustomerAuthenticationByAccessToken(accessToken);
        return customerAuthEntity.getCustomer();
    }

    /**
     * Method takes updated CustomerEntity and stores it to the database
     *
     * @param customerEntity Updated CustomerEntity
     * @return Updated CustomerEntity
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerEntity updateCustomer(final CustomerEntity customerEntity) {
        return customerDao.updateCustomer(customerEntity);
    }

    /**
     * Method takes customer's old & new passwords and updates it in the database
     *
     * @param oldPassword    Customer's old password
     * @param newPassword    Customer's new password
     * @param customerEntity CustomerEntity with old Password
     * @return Updated CustomerEntity with new password
     * @throws UpdateCustomerException on incorrect old password & invalid new password
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerEntity updateCustomerPassword(final String oldPassword, final String newPassword, final CustomerEntity customerEntity) throws UpdateCustomerException {
        // Check password meets specified minimum requirements
        if (!isStrongPassword(newPassword)) {
            throw new UpdateCustomerException(UCR_001.getCode(), UCR_001.getDefaultMessage());
        } else {
            // Encrypt old password
            final String encryptedOldPassword = PasswordCryptographyProvider.encrypt(oldPassword, customerEntity.getSalt());

            // Check encrypted old password is correct/valid (authorize customer)
            if (encryptedOldPassword != null && encryptedOldPassword.equals(customerEntity.getPassword())) {

                // Encrypt new password
                final String[] encryptedText = passwordCryptographyProvider.encrypt(newPassword);
                customerEntity.setSalt(encryptedText[0]);
                customerEntity.setPassword(encryptedText[1]);

                // Update customer with new password
                return customerDao.updateCustomer(customerEntity);
            } else {
                // Throw error on incorrect old password
                throw new UpdateCustomerException(UCR_004.getCode(), UCR_004.getDefaultMessage());
            }
        }
    }

    /**
     * Method takes customer's access token and returns CustomerAuthEntity
     *
     * @param accessToken Customer's access token
     * @return CustomerAuthEntity of the authenticate customer
     * @throws AuthorizationFailedException on invalid/expired/non-existent access token
     */
    public CustomerAuthEntity getCustomerAuthenticationByAccessToken(final String accessToken) throws AuthorizationFailedException {
        // Get customer authentication by access token
        final CustomerAuthEntity customerAuthEntity = customerDao.getCustomerAuthenticationByAccessToken(accessToken);
        if (customerAuthEntity != null) {
            // Throw error if access token has expired
            if (customerAuthEntity.getExpiresAt().isBefore(LocalDateTime.now())) {
                throw new AuthorizationFailedException(ATHR_003.getCode(), ATHR_003.getDefaultMessage());
            } else {
                // Throw error if access token has previously been invalidated
                if (customerAuthEntity.getLogoutAt() != null) {
                    throw new AuthorizationFailedException(ATHR_002.getCode(), ATHR_002.getDefaultMessage());
                } else {
                    // Return CustomerAuthEntity
                    return customerAuthEntity;
                }
            }
        }
        // Throw error if no such access token is registered against the customer
        else {
            throw new AuthorizationFailedException(ATHR_001.getCode(), ATHR_001.getDefaultMessage());
        }
    }

    /**
     * Method takes customer's contact number as input and returns CustomerEntity
     *
     * @param contactNumber Customer's contact number
     * @return CustomerEntity with customer information
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerAuthEntity authenticateWithGoogle(final String idTokenString) throws AuthenticationFailedException {
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();

        GoogleIdToken idToken;
        try {
            idToken = verifier.verify(idTokenString);
        } catch (Exception e) {
            throw new AuthenticationFailedException("ATH-004", "Failed to verify Google ID token");
        }

        if (idToken == null) {
            throw new AuthenticationFailedException("ATH-004", "Invalid Google ID token");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        String googleUserId = payload.getSubject();
        String email = payload.getEmail();
        String firstName = (String) payload.get("given_name");
        String lastName = (String) payload.get("family_name");

        if (firstName == null || firstName.isEmpty()) {
            firstName = (String) payload.get("name");
            if (firstName == null || firstName.isEmpty()) {
                firstName = email.split("@")[0];
            }
        }

        CustomerEntity customer = customerDao.getCustomerByProviderId("GOOGLE", googleUserId);

        if (customer == null && email != null) {
            customer = customerDao.getCustomerByEmail(email);
            if (customer != null) {
                customer.setAuthProvider("GOOGLE");
                customer.setProviderId(googleUserId);
                customerDao.updateCustomer(customer);
            }
        }

        if (customer == null) {
            customer = new CustomerEntity();
            customer.setUuid(UUID.randomUUID().toString());
            customer.setFirstName(firstName);
            customer.setLastName(lastName);
            customer.setEmail(email);
            customer.setAuthProvider("GOOGLE");
            customer.setProviderId(googleUserId);
            if (!customerDao.adminExists()) {
                customer.setRole("ADMIN");
            }
            customerDao.saveCustomer(customer);
        }

        JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(googleClientId);
        CustomerAuthEntity authEntity = new CustomerAuthEntity();
        authEntity.setCustomer(customer);
        authEntity.setUuid(UUID.randomUUID().toString());
        ZonedDateTime loginAt = ZonedDateTime.now();
        ZonedDateTime expiresAt = loginAt.plusHours(AppConstants.EIGHT_8);
        authEntity.setLoginAt(loginAt.toLocalDateTime());
        authEntity.setExpiresAt(expiresAt.toLocalDateTime());
        authEntity.setAccessToken(jwtTokenProvider.generateToken(customer.getUuid(), loginAt, expiresAt));
        return customerDao.saveCustomerAuthentication(authEntity);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerAuthEntity authenticateWithFacebook(String accessToken)
            throws AuthenticationFailedException {
        Map<String, Object> fbProfile = verifyFacebookToken(accessToken);
        if (fbProfile == null) {
            throw new AuthenticationFailedException("ATH-005", "Invalid Facebook access token");
        }

        String fbUserId = (String) fbProfile.get("id");
        String email = (String) fbProfile.get("email");
        String name = (String) fbProfile.get("name");

        return findOrCreateOAuthUser("FACEBOOK", fbUserId, email, name);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerAuthEntity authenticateWithApple(String identityToken)
            throws AuthenticationFailedException {
        Map<String, Object> appleClaims = verifyAppleToken(identityToken);
        if (appleClaims == null) {
            throw new AuthenticationFailedException("ATH-006", "Invalid Apple identity token");
        }

        String appleUserId = (String) appleClaims.get("sub");
        String email = (String) appleClaims.get("email");
        String name = email != null ? email.split("@")[0] : "Apple User";

        return findOrCreateOAuthUser("APPLE", appleUserId, email, name);
    }

    private CustomerAuthEntity findOrCreateOAuthUser(String provider, String providerId,
                                                      String email, String name)
            throws AuthenticationFailedException {
        CustomerEntity customer = customerDao.getCustomerByProviderId(provider, providerId);

        if (customer == null && email != null) {
            customer = customerDao.getCustomerByEmail(email);
            if (customer != null) {
                customer.setAuthProvider(provider);
                customer.setProviderId(providerId);
                customerDao.updateCustomer(customer);
            }
        }

        if (customer == null) {
            customer = new CustomerEntity();
            customer.setUuid(UUID.randomUUID().toString());
            String firstName = name;
            String lastName = null;
            if (name != null && name.contains(" ")) {
                firstName = name.substring(0, name.indexOf(' '));
                lastName = name.substring(name.indexOf(' ') + 1);
            }
            customer.setFirstName(firstName != null ? firstName : "User");
            customer.setLastName(lastName);
            customer.setEmail(email);
            customer.setAuthProvider(provider);
            customer.setProviderId(providerId);
            if (!customerDao.adminExists()) {
                customer.setRole("ADMIN");
            }
            customerDao.saveCustomer(customer);
        }

        JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(googleClientId);
        CustomerAuthEntity authEntity = new CustomerAuthEntity();
        authEntity.setCustomer(customer);
        authEntity.setUuid(UUID.randomUUID().toString());
        ZonedDateTime loginAt = ZonedDateTime.now();
        ZonedDateTime expiresAt = loginAt.plusHours(AppConstants.EIGHT_8);
        authEntity.setLoginAt(loginAt.toLocalDateTime());
        authEntity.setExpiresAt(expiresAt.toLocalDateTime());
        authEntity.setAccessToken(jwtTokenProvider.generateToken(customer.getUuid(), loginAt, expiresAt));
        return customerDao.saveCustomerAuthentication(authEntity);
    }

    private Map<String, Object> verifyFacebookToken(String accessToken) {
        if (facebookAppId == null || facebookAppId.isBlank()) {
            logger.warn("FACEBOOK_APP_ID not configured — using stubbed verification");
            return null;
        }
        try {
            java.net.URL url = new java.net.URI(
                    "https://graph.facebook.com/me?fields=id,name,email&access_token=" + accessToken)
                    .toURL();
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            if (conn.getResponseCode() != 200) return null;

            String body = new String(conn.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            com.google.api.client.json.gson.GsonFactory gsonFactory = GsonFactory.getDefaultInstance();
            @SuppressWarnings("unchecked")
            Map<String, Object> result = gsonFactory.createJsonParser(body).parse(Map.class);
            if (result.get("id") == null) return null;
            return result;
        } catch (Exception e) {
            logger.warn("Facebook token verification failed: {}", e.getMessage());
            return null;
        }
    }

    private volatile com.nimbusds.jose.jwk.JWKSet appleJwkSet;
    private volatile long appleJwkSetFetchedAt;
    private static final long JWKS_CACHE_TTL_MS = 24 * 60 * 60 * 1000L;

    private com.nimbusds.jose.jwk.JWKSet getAppleJwkSet() throws Exception {
        if (appleJwkSet != null && (System.currentTimeMillis() - appleJwkSetFetchedAt) < JWKS_CACHE_TTL_MS) {
            return appleJwkSet;
        }
        appleJwkSet = com.nimbusds.jose.jwk.JWKSet.load(
                new java.net.URI("https://appleid.apple.com/auth/keys").toURL());
        appleJwkSetFetchedAt = System.currentTimeMillis();
        return appleJwkSet;
    }

    private Map<String, Object> verifyAppleToken(String identityToken) {
        if (appleClientId == null || appleClientId.isBlank()) {
            logger.warn("APPLE_CLIENT_ID not configured");
            return null;
        }
        try {
            com.nimbusds.jwt.SignedJWT signedJWT = com.nimbusds.jwt.SignedJWT.parse(identityToken);

            String kid = signedJWT.getHeader().getKeyID();
            com.nimbusds.jose.jwk.JWKSet jwkSet = getAppleJwkSet();
            com.nimbusds.jose.jwk.JWK jwk = jwkSet.getKeyByKeyId(kid);
            if (jwk == null) {
                logger.warn("Apple JWKS has no key for kid={}", kid);
                return null;
            }

            com.nimbusds.jose.proc.JWSVerificationKeySelector<com.nimbusds.jose.proc.SecurityContext> keySelector =
                    new com.nimbusds.jose.proc.JWSVerificationKeySelector<>(
                            signedJWT.getHeader().getAlgorithm(),
                            new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(jwkSet));

            com.nimbusds.jwt.proc.DefaultJWTProcessor<com.nimbusds.jose.proc.SecurityContext> processor =
                    new com.nimbusds.jwt.proc.DefaultJWTProcessor<>();
            processor.setJWSKeySelector(keySelector);

            com.nimbusds.jwt.JWTClaimsSet claimsSet = processor.process(signedJWT, null);

            if (!"https://appleid.apple.com".equals(claimsSet.getIssuer())) {
                logger.warn("Apple token issuer mismatch: {}", claimsSet.getIssuer());
                return null;
            }
            if (!claimsSet.getAudience().contains(appleClientId)) {
                logger.warn("Apple token audience mismatch");
                return null;
            }
            if (claimsSet.getExpirationTime() != null
                    && claimsSet.getExpirationTime().before(new java.util.Date())) {
                logger.warn("Apple token expired");
                return null;
            }

            Map<String, Object> claims = new java.util.HashMap<>();
            claims.put("sub", claimsSet.getSubject());
            claims.put("email", claimsSet.getStringClaim("email"));
            claims.put("iss", claimsSet.getIssuer());
            claims.put("aud", appleClientId);
            return claims;
        } catch (Exception e) {
            logger.warn("Apple token verification failed: {}", e.getMessage());
            return null;
        }
    }

    private CustomerEntity getCustomerByContactNumber(final String contactNumber) {
        return customerDao.getCustomerByContactNumber(contactNumber);
    }


    // This method users regular expressions to guage the strength of a user's
    // password returns password score

    /**
     * Check if password strength meets minimum specifications
     *
     * @param password Customer's password
     * @return true if password meets minimum requirements else false
     */
    private boolean isStrongPassword(final String password) {
        return password.matches(AppConstants.REG_EXP_PASSWD_UPPER_CASE_CHAR) && password.matches(AppConstants.REG_EXP_PASSWD_SPECIAL_CHAR) && password.matches(AppConstants.REG_EXP_PASSWD_DIGIT) && (password.length() > AppConstants.SEVEN_7);
    }

    /**
     * Check's if customer's contact number is valid
     *
     * @param contactNumber Customer's contact number
     * @return true if contact number is numeric and or length 10
     */
    private boolean isValidContactNumber(final String contactNumber) {
        return StringUtils.isNumeric(contactNumber) && (contactNumber.length() == AppConstants.NUMBER_10);
    }

    /**
     * Check's if customer's email is valid
     *
     * @param email Customer's email
     * @return true is email format is correct else false
     */
    private boolean isValidEmail(final String email) {
        return email.matches(AppConstants.REG_EXP_VALID_EMAIL);
    }


}
