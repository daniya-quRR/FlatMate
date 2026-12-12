package com.kz.flatmate;

import com.kz.flatmate.model.User;
import com.kz.flatmate.model.UserDTO;
import com.kz.flatmate.repository.UserRepository;
import com.kz.flatmate.model.ChatMessage;
import com.kz.flatmate.repository.ChatMessageRepository;
import com.kz.flatmate.model.RoommateMatch;
import com.kz.flatmate.model.PaymentReceiptReview;
import com.kz.flatmate.repository.RoommateMatchRepository;
import com.kz.flatmate.repository.PaymentReceiptReviewRepository;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class FlatmateController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private CompatibilityService compatibilityService;

    @Autowired
    private RoommateMatchRepository roommateMatchRepository;

    @Autowired
    private PaymentReceiptReviewRepository paymentReceiptReviewRepository;

    @Value("${flatmate.admin.email:}")
    private String adminEmail;

    @GetMapping("/")
    public String showIndex() {
        return "index";
    }

    // Страница входа/регистрации
    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    // API для авторизации по email и password (Обычный текст без хэширования)
    @PostMapping("/api/auth/login")
    @ResponseBody
    public String login(@RequestParam String email, @RequestParam String password, HttpSession session) {
        User user = userRepository.findByEmail(email);
        
        // Сравниваем пароли как обычные строки текста
        if (user != null && user.getPassword().equals(password)) {
            user.setLastLoginAt(java.time.LocalDateTime.now());
            userRepository.save(user);
            
            session.setAttribute("currentUser", user); 
            return "ok";
        }
        return "error";
    }

    // API для регистрации нового студента (Обычный текст без хэширования)
    @PostMapping("/api/auth/register")
    @ResponseBody
    public String register(@RequestParam String email, @RequestParam String password, @RequestParam String name) {
        if (userRepository.findByEmail(email) != null) {
            return "exists";
        }
        User newUser = new User();
        newUser.setEmail(email);
        newUser.setPassword(password); // Сохраняем пароль обычным текстом, как ввёл пользователь
        newUser.setName(name);
        
        newUser.setCleanliness("normal");
        newUser.setSleepMode("normal");
        newUser.setNoiseLevel("normal");
        newUser.setGuests("sometimes");
        newUser.setSmoking("no");
        newUser.setPets("no");
        newUser.setSociability("balanced");
        newUser.setSearchStatus("active");
        newUser.setGender("female");          
        newUser.setPreferredGender("any"); 
        
        newUser.setCreatedAt(java.time.LocalDateTime.now());
        
        userRepository.save(newUser);
        return "ok";
    }

    // Выгружает анкету СТРОГО текущего залогиненного пользователя
    @GetMapping("/profile")
    public String showProfile(Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login"; 
        }

        User userFromDb = userRepository.findById(currentUser.getId()).orElse(currentUser);
        model.addAttribute("user", userFromDb);
        return "profile";
    }

    // Сохраняет/обновляет анкету текущего пользователя
    @PostMapping("/profile/save")
    public String saveProfile(@ModelAttribute("user") User user, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }
        try {
            user.setId(currentUser.getId());
            user.setEmail(currentUser.getEmail());
            user.setPassword(currentUser.getPassword()); // Передаем обычный пароль без изменений
            
            if (user.getPhoto() == null || user.getPhoto().isEmpty()) {
                user.setPhoto(currentUser.getPhoto());
            }
            if (user.getCreatedAt() == null) {
                user.setCreatedAt(currentUser.getCreatedAt());
            }
            if (user.getGender() == null) {
                user.setGender(currentUser.getGender());
            }
            if (user.getPreferredGender() == null) {
                user.setPreferredGender(currentUser.getPreferredGender());
            }

            userRepository.save(user);
            return "redirect:/matches";
        } catch (Exception e) {
            return "redirect:/profile?error";
        }
    }
    
    // БЭКЭНД-ОПТИМИЗАЦИЯ: Фоновый JSON эндпоинт для загрузки 60+ пользователей без падения фронтенда
        // Облегченный и безопасный эндпоинт для быстрой загрузки ленты
    @GetMapping("/api/users")
    @ResponseBody
    public java.util.List<UserDTO> getAllUsersForFeed(HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return java.util.List.of();
        }
        
        User freshUser = userRepository.findById(currentUser.getId()).orElse(currentUser);
        String myPref = freshUser.getPreferredGender() != null ? freshUser.getPreferredGender() : "any";
        String myGender = freshUser.getGender() != null ? freshUser.getGender() : "female";
        
        return userRepository.findAll().stream()
            .filter(u -> u.getId() != null && !u.getId().equals(freshUser.getId()))
            .filter(u -> {
                String userGender = u.getGender() != null ? u.getGender() : "female";
                String userPref = u.getPreferredGender() != null ? u.getPreferredGender() : "any";

                if (!"any".equals(myPref) && !myPref.equals(userGender)) return false;
                if (!"any".equals(userPref) && !userPref.equals(myGender)) return false;
                return true;
            })
            .map(UserDTO::new)
            .toList();
    }

    @GetMapping("/api/roommate-matches")
    @ResponseBody
    public java.util.List<Long> getConfirmedRoommateMatches(HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) return java.util.List.of();

        try {
            return roommateMatchRepository.findAll().stream()
                    .filter(RoommateMatch::isCohabitationVerified)
                    .flatMap(match -> java.util.stream.Stream.of(match.getUserOneId(), match.getUserTwoId()))
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
        } catch (Exception e) {
            return java.util.List.of();
        }
    }

       @PostMapping("/roommate-match/{id}/confirm")
    public String confirmRoommateMatch(@PathVariable Long id,
                                       HttpSession session,
                                       RedirectAttributes redirectAttributes) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }
        if (currentUser.getId().equals(id)) {
            return "redirect:/profile/view/" + id;
        }

        try {
            Long one = Math.min(currentUser.getId(), id);
            Long two = Math.max(currentUser.getId(), id);

            RoommateMatch match = roommateMatchRepository
                    .findByUserOneIdAndUserTwoId(one, two)
                    .orElseGet(() -> {
                        RoommateMatch m = new RoommateMatch();
                        m.setUserOneId(one);
                        m.setUserTwoId(two);
                        m.setUserOneConfirmed(false);
                        m.setUserTwoConfirmed(false);
                        m.setUserOnePaymentSubmitted(false);
                        m.setUserTwoPaymentSubmitted(false);
                        m.setUserOnePaymentApproved(false);
                        m.setUserTwoPaymentApproved(false);
                        m.setUserOneLivesTogetherConfirmed(false);
                        m.setUserTwoLivesTogetherConfirmed(false);
                        m.setUserOnePhotoConsent(false);
                        m.setUserTwoPhotoConsent(false);
                        m.setCohabitationVerified(false);
                        return m;
                    });

            if (currentUser.getId().equals(one)) {
                match.setUserOneConfirmed(true);
            } else {
                match.setUserTwoConfirmed(true);
            }

            roommateMatchRepository.save(match);
            redirectAttributes.addFlashAttribute("matchPaymentMessage", "Подтверждение сохранено! Как только сосед нажмёт кнопку со своей стороны, откроется окно оплаты.");
        } catch (Exception e) {
            e.printStackTrace(); // Выведет точную причину в логи Render, если база снова не примет
            redirectAttributes.addFlashAttribute("matchPaymentError", "Ошибка сохранения: " + e.getMessage());
        }

        return "redirect:/profile/view/" + id;
    }


    // Лента матчей с защитой от null в диалогах
    @GetMapping("/matches")
    public String showMatches(Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }
        
        User freshUser = userRepository.findById(currentUser.getId()).orElse(currentUser);
        session.setAttribute("currentUser", freshUser);
        model.addAttribute("currentUser", freshUser);
        model.addAttribute("isAdmin", isAdmin(freshUser));

        java.util.Set<Long> dialogUserIds = new java.util.HashSet<>();
        for (ChatMessage m : chatMessageRepository.findAll()) {
            if (freshUser.getId().equals(m.getSenderId()) && m.getReceiverId() != null) {
                dialogUserIds.add(m.getReceiverId());
            } else if (freshUser.getId().equals(m.getReceiverId()) && m.getSenderId() != null) {
                dialogUserIds.add(m.getSenderId());
            }
        }
        model.addAttribute("dialogUsers", userRepository.findAllById(dialogUserIds));

        return "matches";
    }

    // Профиль соседа с анализом совместимости
        // Профиль соседа с анализом совместимости (защищённый от ошибки 500 на Render)
    @GetMapping("/profile/view/{id}")
    public String viewProfile(@PathVariable Long id, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }

        currentUser = userRepository.findById(currentUser.getId()).orElse(null);
        if (currentUser == null) {
            session.invalidate();
            return "redirect:/login";
        }
        session.setAttribute("currentUser", currentUser);

        // Всегда передаём текущего пользователя и дефолтные флаги в шаблон, чтобы Thymeleaf не падал
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("roommateMatchConfirmedByMe", false);
        model.addAttribute("roommateMatchConfirmed", false);
        model.addAttribute("roommateMatchConfirmedByThem", false);
        model.addAttribute("roommateMatchId", null);
        model.addAttribute("myPaymentSubmitted", false);
        model.addAttribute("myPaymentApproved", false);
        model.addAttribute("otherPaymentApproved", false);
        model.addAttribute("bothPaymentsApproved", false);
        model.addAttribute("myLivesTogetherConfirmed", false);
        model.addAttribute("otherLivesTogetherConfirmed", false);
        model.addAttribute("cohabitationVerified", false);
        model.addAttribute("cohabitationSubmitted", false);
        model.addAttribute("hasCohabitationPhoto", false);

        User roommate = userRepository.findById(id).orElse(null);
        if (roommate == null) {
            return "redirect:/matches";
        }

        model.addAttribute("profileUser", roommate);

        // Защищаем работу с таблицей мэтчей на случай сбоев базы на Render
        if (!currentUser.getId().equals(roommate.getId())) {
            try {
                Long one = Math.min(currentUser.getId(), roommate.getId());
                Long two = Math.max(currentUser.getId(), roommate.getId());
                RoommateMatch match = roommateMatchRepository.findByUserOneIdAndUserTwoId(one, two).orElse(null);
                boolean confirmedByMe = match != null && (currentUser.getId().equals(one)
                        ? match.isUserOneConfirmed() : match.isUserTwoConfirmed());
                model.addAttribute("roommateMatchConfirmedByMe", confirmedByMe);
                model.addAttribute("roommateMatchConfirmed", match != null && match.isConfirmed());
                model.addAttribute("roommateMatchConfirmedByThem", match != null && (currentUser.getId().equals(one)
                        ? match.isUserTwoConfirmed() : match.isUserOneConfirmed()));
                model.addAttribute("roommateMatchId", match == null ? null : match.getId());
                if (match != null && match.isConfirmed()) {
                    boolean isOne = currentUser.getId().equals(one);
                    model.addAttribute("kaspiRecipient", "Дания Х.");
                    model.addAttribute("kaspiPhone", "8 705 195 03 18");
                    model.addAttribute("matchPaymentCode", "FM-" + match.getId());
                    model.addAttribute("myPaymentSubmitted", isOne ? match.isUserOnePaymentSubmitted() : match.isUserTwoPaymentSubmitted());
                    model.addAttribute("myPaymentApproved", isOne ? match.isUserOnePaymentApproved() : match.isUserTwoPaymentApproved());
                    model.addAttribute("otherPaymentApproved", isOne ? match.isUserTwoPaymentApproved() : match.isUserOnePaymentApproved());
                    model.addAttribute("bothPaymentsApproved", match.hasBothPaymentsApproved());
                    model.addAttribute("myLivesTogetherConfirmed", isOne ? match.isUserOneLivesTogetherConfirmed() : match.isUserTwoLivesTogetherConfirmed());
                    model.addAttribute("otherLivesTogetherConfirmed", isOne ? match.isUserTwoLivesTogetherConfirmed() : match.isUserOneLivesTogetherConfirmed());
                    model.addAttribute("cohabitationVerified", match.isCohabitationVerified());
                    model.addAttribute("cohabitationSubmitted", match.isCohabitationSubmitted());
                    model.addAttribute("hasCohabitationPhoto", match.getCohabitationProofPhoto() != null && !match.getCohabitationProofPhoto().isBlank());
                }
            } catch (Exception e) {
                System.out.println("Ошибка при загрузке мэтча на Render: " + e.getMessage());
            }

            // Защищаем расчёт совместимости, если у кого-то пустые поля в облачной базе
            try {
                CompatibilityService.Result result = compatibilityService.compare(currentUser, roommate);
                model.addAttribute("compatibility", result);
            } catch (Exception e) {
                System.out.println("Ошибка расчёта совместимости: " + e.getMessage());
            }
        }

        return "profile-view";
    }

      

    @PostMapping("/roommate-match/{id}/payment")
    public String submitMatchPayment(@PathVariable Long id,
                                     @RequestParam("receipt") MultipartFile receipt,
                                     @RequestParam("reference") String reference,
                                     HttpSession session,
                                     RedirectAttributes redirectAttributes) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) return "redirect:/login";
        RoommateMatch match = findPairMatch(currentUser.getId(), id);
        if (match == null || !match.isConfirmed()) return "redirect:/profile/view/" + id;
        String proof = imageDataUrl(receipt);
        if (proof == null || reference == null || reference.isBlank() || reference.length() > 100) {
            redirectAttributes.addFlashAttribute("matchPaymentError", "Загрузите чек (JPG, PNG или WebP, до 5 МБ) и укажите код перевода.");
            return "redirect:/profile/view/" + id;
        }

        if (currentUser.getId().equals(match.getUserOneId())) {
            match.setUserOnePaymentSubmitted(true);
            match.setUserOnePaymentApproved(false);
            match.setUserOnePaymentProof(proof);
            match.setUserOnePaymentReference(reference.trim());
        } else {
            match.setUserTwoPaymentSubmitted(true);
            match.setUserTwoPaymentApproved(false);
            match.setUserTwoPaymentProof(proof);
            match.setUserTwoPaymentReference(reference.trim());
        }
        roommateMatchRepository.save(match);
        PaymentReceiptReview receiptReview = new PaymentReceiptReview();
        receiptReview.setMatchId(match.getId());
        receiptReview.setUserId(currentUser.getId());
        receiptReview.setProof(proof);
        receiptReview.setReference(reference.trim());
        receiptReview.setSubmittedAt(java.time.LocalDateTime.now());
        receiptReview.setStatus("PENDING");
        paymentReceiptReviewRepository.save(receiptReview);
        redirectAttributes.addFlashAttribute("matchPaymentMessage", "Чек отправлен на проверку.");
        return "redirect:/profile/view/" + id;
    }

    @PostMapping("/roommate-match/{id}/cohabitation")
    public String submitCohabitationProof(@PathVariable Long id,
                                           @RequestParam(name = "livingPhoto", required = false) MultipartFile livingPhoto,
                                           @RequestParam(name = "confirmLiving", defaultValue = "false") boolean confirmLiving,
                                           @RequestParam(name = "photoConsent", defaultValue = "false") boolean photoConsent,
                                           HttpSession session,
                                           RedirectAttributes redirectAttributes) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) return "redirect:/login";
        RoommateMatch match = findPairMatch(currentUser.getId(), id);
        if (match == null || !match.isConfirmed() || !match.hasBothPaymentsApproved()) {
            return "redirect:/profile/view/" + id;
        }
        String newPhoto = livingPhoto == null || livingPhoto.isEmpty() ? null : imageDataUrl(livingPhoto);
        if (!confirmLiving || !photoConsent || (livingPhoto != null && !livingPhoto.isEmpty() && newPhoto == null)
                || (match.getCohabitationProofPhoto() == null && newPhoto == null)) {
            redirectAttributes.addFlashAttribute("cohabitationError", "Подтвердите совместное проживание, согласие на проверку и загрузите общее фото.");
            return "redirect:/profile/view/" + id;
        }
        if (newPhoto != null) match.setCohabitationProofPhoto(newPhoto);
        if (currentUser.getId().equals(match.getUserOneId())) {
            match.setUserOneLivesTogetherConfirmed(true);
            match.setUserOnePhotoConsent(true);
        } else {
            match.setUserTwoLivesTogetherConfirmed(true);
            match.setUserTwoPhotoConsent(true);
        }
        roommateMatchRepository.save(match);
        redirectAttributes.addFlashAttribute("cohabitationMessage", "Подтверждение отправлено. Оно станет проверяемым после согласия обоих.");
        return "redirect:/profile/view/" + id;
    }

    @GetMapping("/admin/reviews")
    public String showAdminReviews(Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (!isAdmin(currentUser)) return "redirect:/matches";
        java.util.List<RoommateMatch> allMatches = roommateMatchRepository.findAll();
        allMatches.forEach(this::backfillCurrentReceiptsIntoHistory);
        model.addAttribute("paymentReviews", allMatches.stream()
                .filter(m -> (m.isUserOnePaymentSubmitted() && !m.isUserOnePaymentApproved())
                        || (m.isUserTwoPaymentSubmitted() && !m.isUserTwoPaymentApproved()))
                .map(this::reviewRow).toList());
        model.addAttribute("cohabitationReviews", allMatches.stream()
                .filter(m -> m.isCohabitationSubmitted() && !m.isCohabitationVerified())
                .map(this::reviewRow).toList());
        model.addAttribute("cohabitationHistory", allMatches.stream()
                .filter(RoommateMatch::isCohabitationVerified)
                .sorted(java.util.Comparator.comparing(RoommateMatch::getCohabitationVerifiedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .map(this::reviewRow).toList());
        model.addAttribute("paymentHistory", paymentReceiptReviewRepository.findAllByOrderBySubmittedAtDesc().stream()
                .map(this::paymentHistoryRow).toList());
        return "admin-reviews";
    }

    @PostMapping("/admin/reviews/{matchId}/payment/{userId}/{decision}")
    public String reviewPayment(@PathVariable Long matchId, @PathVariable Long userId,
                                @PathVariable String decision, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (!isAdmin(currentUser)) return "redirect:/matches";
        RoommateMatch match = roommateMatchRepository.findById(matchId).orElse(null);
        if (match == null || (!userId.equals(match.getUserOneId()) && !userId.equals(match.getUserTwoId()))) return "redirect:/admin/reviews";
        boolean one = userId.equals(match.getUserOneId());
        boolean submitted = one ? match.isUserOnePaymentSubmitted() : match.isUserTwoPaymentSubmitted();
        if (!submitted) return "redirect:/admin/reviews";
        boolean approve = "approve".equals(decision);
        if (!approve && !"resubmit".equals(decision)) return "redirect:/admin/reviews";
        PaymentReceiptReview receiptReview = paymentReceiptReviewRepository
                .findByMatchIdAndUserIdOrderBySubmittedAtDesc(matchId, userId).stream()
                .filter(review -> "PENDING".equals(review.getStatus()))
                .findFirst().orElseGet(() -> createLegacyReceiptReview(match, userId, one));
        if (receiptReview != null) {
            receiptReview.setStatus(approve ? "APPROVED" : "RESUBMIT_REQUESTED");
            receiptReview.setReviewedAt(java.time.LocalDateTime.now());
            paymentReceiptReviewRepository.save(receiptReview);
        }
        if (one) {
            match.setUserOnePaymentApproved(approve);
            match.setUserOnePaymentApprovedAt(approve ? java.time.LocalDateTime.now() : null);
            if (!approve) { match.setUserOnePaymentSubmitted(false); match.setUserOnePaymentProof(null); match.setUserOnePaymentReference(null); }
        } else {
            match.setUserTwoPaymentApproved(approve);
            match.setUserTwoPaymentApprovedAt(approve ? java.time.LocalDateTime.now() : null);
            if (!approve) { match.setUserTwoPaymentSubmitted(false); match.setUserTwoPaymentProof(null); match.setUserTwoPaymentReference(null); }
        }
        roommateMatchRepository.save(match);
        return "redirect:/admin/reviews";
    }

    @PostMapping("/admin/reviews/{matchId}/cohabitation/{decision}")
    public String reviewCohabitation(@PathVariable Long matchId, @PathVariable String decision, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (!isAdmin(currentUser)) return "redirect:/matches";
        RoommateMatch match = roommateMatchRepository.findById(matchId).orElse(null);
        if (match == null || !match.isCohabitationSubmitted()) return "redirect:/admin/reviews";
        if ("approve".equals(decision)) {
            match.setCohabitationVerified(true);
            match.setCohabitationVerifiedAt(java.time.LocalDateTime.now());
        }
        else if ("resubmit".equals(decision)) {
            match.setCohabitationVerified(false);
            match.setCohabitationVerifiedAt(null);
            match.setCohabitationProofPhoto(null);
            match.setUserOneLivesTogetherConfirmed(false);
            match.setUserTwoLivesTogetherConfirmed(false);
            match.setUserOnePhotoConsent(false);
            match.setUserTwoPhotoConsent(false);
        } else return "redirect:/admin/reviews";
        roommateMatchRepository.save(match);
        return "redirect:/admin/reviews";
    }

    private RoommateMatch findPairMatch(Long currentUserId, Long otherUserId) {
        if (currentUserId.equals(otherUserId)) return null;
        Long one = Math.min(currentUserId, otherUserId);
        Long two = Math.max(currentUserId, otherUserId);
        return roommateMatchRepository.findByUserOneIdAndUserTwoId(one, two).orElse(null);
    }

    private String imageDataUrl(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 5 * 1024 * 1024) return null;
        String type = file.getContentType();
        if (type == null || !java.util.Set.of("image/jpeg", "image/png", "image/webp").contains(type)) return null;
        try { return "data:" + type + ";base64," + java.util.Base64.getEncoder().encodeToString(file.getBytes()); }
        catch (java.io.IOException e) { return null; }
    }

    private boolean isAdmin(User user) {
        return user != null && adminEmail != null && !adminEmail.isBlank()
                && user.getEmail() != null && user.getEmail().equalsIgnoreCase(adminEmail.trim());
    }

    private ReviewRow reviewRow(RoommateMatch match) {
        User one = match.getUserOneId() == null ? null : userRepository.findById(match.getUserOneId()).orElse(null);
        User two = match.getUserTwoId() == null ? null : userRepository.findById(match.getUserTwoId()).orElse(null);
        return new ReviewRow(match, one, two);
    }

    public record ReviewRow(RoommateMatch match, User userOne, User userTwo) {}

    private void backfillCurrentReceiptsIntoHistory(RoommateMatch match) {
        backfillCurrentReceipt(match, match.getUserOneId(), match.getUserOnePaymentProof(),
                match.getUserOnePaymentReference(), match.isUserOnePaymentApproved(), match.isUserOnePaymentSubmitted());
        backfillCurrentReceipt(match, match.getUserTwoId(), match.getUserTwoPaymentProof(),
                match.getUserTwoPaymentReference(), match.isUserTwoPaymentApproved(), match.isUserTwoPaymentSubmitted());
    }

    private void backfillCurrentReceipt(RoommateMatch match, Long userId, String proof, String reference,
                                        boolean approved, boolean submitted) {
        if (userId == null || proof == null || proof.isBlank()) return;
        boolean alreadyArchived = paymentReceiptReviewRepository
                .findByMatchIdAndUserIdOrderBySubmittedAtDesc(match.getId(), userId).stream()
                .anyMatch(review -> java.util.Objects.equals(review.getReference(), reference)
                        && java.util.Objects.equals(review.getProof(), proof));
        if (alreadyArchived) return;
        PaymentReceiptReview history = new PaymentReceiptReview();
        history.setMatchId(match.getId());
        history.setUserId(userId);
        history.setProof(proof);
        history.setReference(reference);
        history.setSubmittedAt(java.time.LocalDateTime.now());
        history.setStatus(approved ? "APPROVED" : submitted ? "PENDING" : "APPROVED");
        if (approved) history.setReviewedAt(java.time.LocalDateTime.now());
        paymentReceiptReviewRepository.save(history);
    }

    private PaymentReceiptReview createLegacyReceiptReview(RoommateMatch match, Long userId, boolean one) {
        String proof = one ? match.getUserOnePaymentProof() : match.getUserTwoPaymentProof();
        if (proof == null || proof.isBlank()) return null;
        PaymentReceiptReview history = new PaymentReceiptReview();
        history.setMatchId(match.getId());
        history.setUserId(userId);
        history.setProof(proof);
        history.setReference(one ? match.getUserOnePaymentReference() : match.getUserTwoPaymentReference());
        history.setSubmittedAt(java.time.LocalDateTime.now());
        history.setStatus("PENDING");
        return paymentReceiptReviewRepository.save(history);
    }

    private PaymentHistoryRow paymentHistoryRow(PaymentReceiptReview review) {
        User user = userRepository.findById(review.getUserId()).orElse(null);
        RoommateMatch match = roommateMatchRepository.findById(review.getMatchId()).orElse(null);
        return new PaymentHistoryRow(review, user, match);
    }

    public record PaymentHistoryRow(PaymentReceiptReview review, User user, RoommateMatch match) {}

    // Открытие чата
    @GetMapping("/chat/{id}")
    public String showChat(@PathVariable Long id, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }

        User freshUser = userRepository.findById(currentUser.getId()).orElse(currentUser);
        session.setAttribute("currentUser", freshUser);

        User chatWithUser = userRepository.findById(id).orElse(null);
        if (chatWithUser == null) {
            return "redirect:/matches";
        }

        model.addAttribute("chatUser", chatWithUser);

        java.util.List<ChatMessage> messages = chatMessageRepository
                .findBySenderIdAndReceiverIdOrSenderIdAndReceiverIdOrderBySentAtAsc(
                        freshUser.getId(), chatWithUser.getId(),
                        chatWithUser.getId(), freshUser.getId()
                );

        model.addAttribute("messages", messages);
        return "chat";
    }

    // Отправка сообщения в чат (ВОССТАНОВЛЕН ПОСЛЕ ОБРЫВА)
    @PostMapping("/chat/{id}/send")
    public String sendMessage(@PathVariable Long id, @RequestParam String content, HttpSession session) {
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            return "redirect:/login";
        }

        if (content == null || content.trim().isEmpty()) {
            return "redirect:/chat/" + id;
        }

        User receiver = userRepository.findById(id).orElse(null);
        if (receiver == null || currentUser.getId().equals(receiver.getId())) {
            return "redirect:/matches";
        }

        ChatMessage message = new ChatMessage();
        message.setSenderId(currentUser.getId());
        message.setReceiverId(receiver.getId());
        message.setContent(content.trim());
        message.setSentAt(java.time.LocalDateTime.now());

        chatMessageRepository.save(message);

        return "redirect:/chat/" + id;
    }

    // Выход из аккаунта
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate(); 
        return "redirect:/";
    }
}
