package org.gamifiedplatform.ai.provider.impl;

import org.gamifiedplatform.ai.provider.AIProvider;
import org.gamifiedplatform.dto.*;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

@Component("ruleBasedAIProvider")
public class RuleBasedEducationalAIProvider implements AIProvider {

    @Override
    public String getProviderName() {
        return "RuleBasedEducationalAI";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public AIChatResponseDto generateChatAnswer(AIChatRequestDto request, String prompt) {
        String q = request.getQuestion() != null ? request.getQuestion().toLowerCase() : "";
        String subject = request.getSubject() != null ? request.getSubject() : "General";
        String studentClass = request.getStudentClass() != null ? request.getStudentClass() : "5";
        boolean isTamil = "ta".equalsIgnoreCase(request.getLanguage());

        String answer;
        List<String> tips = new ArrayList<>();

        if (q.contains("photosynthesis") || q.contains("plant") || q.contains("leaf") || q.contains("sunlight")) {
            if (isTamil) {
                answer = "ஒளிச்சேர்க்கை (Photosynthesis) என்பது தாவரங்கள் சூரிய ஒளி, நீர் மற்றும் காற்றைப் பயன்படுத்தி தங்களுக்குத் தேவையான உணவைத் தயாரிக்கும் இயற்கை முறையாகும்! 🌿☀️ மனிதர்கள் சமைப்பது போல, இலைகள் தாவரத்தின் சமையலறையாக செயல்படுகின்றன.";
                tips.add("இலைகளில் உள்ள குளோரோபில் (பச்சை நிறமி) சூரிய ஒளியை ஈர்க்கிறது.");
                tips.add("தாவரங்கள் நமக்கு சுவாசிக்கத் தேவையான ஆக்ஸிஜனை வெளியிடுகின்றன! 🍃");
            } else {
                answer = "Photosynthesis is how green plants make their own food using sunlight, water from the soil, and carbon dioxide from the air! 🌿 Think of a green leaf as a tiny solar-powered kitchen making sweet food for the tree.";
                tips.add("Leaves have a green magic pigment called Chlorophyll that captures sunlight. ☀️");
                tips.add("During photosynthesis, plants release fresh Oxygen that all of us breathe! 🍃");
            }
        } else if (q.contains("fraction") || q.contains("half") || q.contains("quarter") || q.contains("divide")) {
            if (isTamil) {
                answer = "பின்னம் (Fraction) என்பது ஒரு முழுப் பொருளை சம பங்குகளாகப் பிரிப்பதாகும்! 🍕 உதாரணமாக, 1 ரொட்டியை 2 நண்பர்களுக்கு சரிசமமாகப் பிரித்தால் ஒவ்வொருவருக்கும் 1/2 பங்கு கிடைக்கும்.";
                tips.add("மேல் உள்ள எண் 'தொகுதி' (Numerator) - நீங்கள் எடுக்கும் பங்கு.");
                tips.add("கீழ் உள்ள எண் 'பகுதி' (Denominator) - மொத்த சம பங்குகள்.");
            } else {
                answer = "A Fraction is simply a part of a whole! 🍕 Imagine sharing 1 sweet watermelon among 4 best friends equally. Each friend gets 1/4th of the watermelon!";
                tips.add("The top number (Numerator) tells how many slices you have.");
                tips.add("The bottom number (Denominator) tells total slices the whole was divided into.");
            }
        } else if (q.contains("water cycle") || q.contains("rain") || q.contains("cloud") || q.contains("evaporation")) {
            if (isTamil) {
                answer = "நீர் சுழற்சி (Water Cycle) என்பது பூமியிலுள்ள நீர் ஆவியாகி மேலே சென்று மேகமாகி மீண்டும் மழையாகப் பொழியும் தொடர் பயணமாகும்! 🌧️";
                tips.add("ஆவியாதல் (Evaporation) -> குளிர்ச்சியடைதல் (Condensation) -> மழையாதல் (Precipitation).");
                tips.add("பூமியில் உள்ள அதே நீர் பல மில்லியன் ஆண்டுகளாக சுழற்சியில் உள்ளது!");
            } else {
                answer = "The Water Cycle is Earth's giant recycling system! 🌧️ The sun heats pond water into invisible vapor (Evaporation), clouds form high in the sky (Condensation), and rain falls back to water our crops (Precipitation)!";
                tips.add("Water travels from lakes -> clouds -> rain -> rivers -> back to lakes!");
                tips.add("Every drop of rain you see has been traveling for millions of years!");
            }
        } else if (q.contains("noun") || q.contains("verb") || q.contains("grammar") || q.contains("sentence")) {
            answer = "In grammar, a Noun is the naming word for any person, place, animal, or thing (like 'Kavi', 'Village', 'Peacock', 'Book'). A Verb is an action word telling what someone is doing (like 'Run', 'Play', 'Read')! 📚";
            tips.add("Example: 'Raju (Noun) plays (Verb) football happily.'");
            tips.add("Try spotting 3 nouns around your room right now!");
        } else if (q.contains("gravity") || q.contains("force") || q.contains("energy")) {
            answer = "Gravity is an invisible superpower of planet Earth that pulls everything towards its center! 🍎 That's why when a ripe mango falls from a tree, it drops down to the ground instead of flying up to the moon.";
            tips.add("Discovered by Sir Isaac Newton when watching an apple fall.");
            tips.add("Without gravity, we would all float in space like astronauts!");
        } else {
            // General contextual answer for Class
            if (isTamil) {
                answer = "சிறப்பான கேள்வி! நீங்கள் கேட்ட கருத்தை எளிய முறையில் புரிந்துகொள்ளலாம்: இது உங்கள் " + (request.getLessonId() != null ? "பாடத்தின்" : "பாடப்பிரிவின்") + " முக்கிய பகுதியாகும். தொடர்ந்து விளையாடிப் பயிற்சி செய்வதன் மூலம் இதில் முழு தேர்ச்சி பெறலாம்! ⭐";
                tips.add("விளையாட்டு வினாடி வினாவை முடித்து கூடுதல் XP மற்றும் Coins பெறுங்கள்!");
                tips.add("சந்தேகங்களை ஆசிரியரிடமும் சக மாணவர்களுடனும் பகிர்ந்து விவாதிக்கவும்.");
            } else {
                answer = "Great question! Let's understand this simply: Every concept in your " + subject + " lesson connects to the everyday world around your village and school. Keep exploring and asking curious questions! 🌟";
                tips.add("Complete the lesson game to test your mastery and earn bonus XP!");
                tips.add("Try explaining this concept to a friend or parent today to remember it forever!");
            }
        }

        return AIChatResponseDto.builder()
                .answer(answer)
                .relatedTips(tips)
                .studentClass(studentClass)
                .lessonId(request.getLessonId())
                .language(isTamil ? "ta" : "en")
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public StoryResponseDto generateStory(StoryRequestDto request, String prompt) {
        String topic = request.getTopic() != null ? request.getTopic() : "The Joy of Learning";
        String studentClass = request.getStudentClass() != null ? request.getStudentClass() : "4";
        boolean isTamil = "ta".equalsIgnoreCase(request.getLanguage());

        int grade = 4;
        try {
            grade = Integer.parseInt(studentClass.replaceAll("[^0-9]", ""));
        } catch (Exception ignored) {}

        String title;
        List<String> characters = new ArrayList<>();
        String storyText;
        String learningObjective;
        List<String> examples = new ArrayList<>();
        String moral;
        String summary;

        if (grade <= 3) {
            // Class 1-3: Cartoon Style
            title = isTamil ? "சிந்து அணிலும் மாய மரமும்: " + topic : "Chintu Squirrel & The Magical Tree of " + topic;
            characters = Arrays.asList("Chintu the Squirrel 🐿️", "Golu the Elephant 🐘", "Wise Owl Master 🦉");
            storyText = "Once upon a time in the joyful Nandan Green Forest, little Chintu the squirrel found a strange glowing leaf. Chintu wondered how the trees always grew sweet nuts and fruits even in the hot summer. Wise Owl perched on a neem branch and smiled warmly: 'Dear Chintu, every leaf is a mini kitchen using sunlight to cook sweet berries for everyone!' Chintu and Golu clapped their paws with delight, promising to plant two new seeds near the village pond every single week.";
            learningObjective = "Understand the fundamental basics of " + topic + " through joyful nature observation.";
            examples = Arrays.asList("Leaves absorbing bright sunshine to grow green", "Animals living happily in harmony with nature");
            moral = "Curiosity and love for nature make every child a true champion.";
            summary = "Nature provides everything we need when we observe carefully and work together!";
        } else if (grade <= 5) {
            // Class 4-5: Adventure Style
            title = isTamil ? "சுந்தரபுரக் கிராமத்தின் சாகசப் பயணம்: " + topic : "The Great Village Quest of Sundarpur: " + topic;
            characters = Arrays.asList("Ananya the Explorer 🧭", "Mani the Puzzle Master 🧩", "Professor Velu 🔭");
            storyText = "During the annual monsoon vacation in Sundarpur village, Ananya and Mani discovered an antique riddle map locked inside the school science cabinet. To unlock the treasure chest, they had to solve the mystery of " + topic + "! Combining their classroom knowledge with practical village clues—from the flow of the canal waters to the shadows cast by the temple sundial—the dynamic duo cracked the final code. They discovered the greatest treasure of all: the power of applied science to solve real village challenges!";
            learningObjective = "Apply the core concepts of " + topic + " to solve hands-on problem-solving puzzles.";
            examples = Arrays.asList("Using fractions to divide farmland irrigation waters fairly", "Observing shadows to understand earth's rotation and time");
            moral = "Teamwork, logic, and scientific thinking turn everyday hurdles into glorious victories.";
            summary = "Knowledge is the ultimate superpower that brings prosperity to our community.";
        } else {
            // Class 6-8: Real-World Context
            title = isTamil ? "பசுமை கிராமத்தின் அறிவியல் புரட்சி: " + topic : "The Green Village Innovation: Mastering " + topic;
            characters = Arrays.asList("Kavitha the Young Inventor 💡", "Farmer Raman 🌾", "Dr. Aravind 🧪");
            storyText = "In a thriving rural agricultural district, young 7th-grade student Kavitha noticed that crop yields could be doubled with smart resource management. Applying the foundational principles of " + topic + ", Kavitha built a low-cost village model demonstrated at the district science fair. Farmer Raman was amazed to see how textbook theories directly answered soil fertility, energy conservation, and efficient problem solving. The village council unanimously awarded Kavitha the Young Scientist Honor for making learning meaningful and practical!";
            learningObjective = "Master higher-order thinking and real-world practical applications of " + topic + ".";
            examples = Arrays.asList("Optimizing water distribution using proportional ratios", "Converting agricultural residues into clean bio-energy");
            moral = "True education bridges classroom concepts with practical community progress.";
            summary = "When rural students master STEM principles, they build the future of their nation.";
        }

        return StoryResponseDto.builder()
                .title(title)
                .characters(characters)
                .storyText(storyText)
                .learningObjective(learningObjective)
                .examples(examples)
                .moral(moral)
                .summary(summary)
                .classLevel("Class " + grade)
                .language(isTamil ? "ta" : "en")
                .build();
    }

    @Override
    public List<GeneratedQuestionDto> generateQuestions(QuestionGenerateRequestDto request, String prompt) {
        String topic = request.getTopic() != null ? request.getTopic() : "General Knowledge";
        String difficulty = request.getDifficulty() != null ? request.getDifficulty() : "MEDIUM";
        String qType = request.getQuestionType() != null ? request.getQuestionType() : "MCQ";
        int count = request.getNumberOfQuestions() != null ? Math.min(Math.max(1, request.getNumberOfQuestions()), 10) : 5;

        List<GeneratedQuestionDto> list = new ArrayList<>();

        // Generate tailored curriculum questions based on topic and difficulty
        for (int i = 1; i <= count; i++) {
            GeneratedQuestionDto q = new GeneratedQuestionDto();
            q.setDifficulty(difficulty);
            q.setQuestionType(qType);
            q.setXpReward(difficulty.equalsIgnoreCase("HARD") ? 30 : difficulty.equalsIgnoreCase("MEDIUM") ? 20 : 10);

            if (topic.toLowerCase().contains("plant") || topic.toLowerCase().contains("photo") || topic.toLowerCase().contains("science")) {
                if (i == 1) {
                    q.setQuestion("Which part of a plant is primarily responsible for absorbing water and minerals from the soil?");
                    q.setOption1("Flower");
                    q.setOption2("Roots");
                    q.setOption3("Leaves");
                    q.setOption4("Fruit");
                    q.setCorrectAnswer("Roots");
                    q.setExplanation("Roots anchor the plant firmly and absorb essential water and nutrients from underground.");
                } else if (i == 2) {
                    q.setQuestion("What green pigment inside leaves captures sunlight during photosynthesis?");
                    q.setOption1("Hemoglobin");
                    q.setOption2("Chlorophyll");
                    q.setOption3("Melanin");
                    q.setOption4("Carotene");
                    q.setCorrectAnswer("Chlorophyll");
                    q.setExplanation("Chlorophyll gives leaves their green color and traps solar energy for food synthesis.");
                } else if (i == 3) {
                    q.setQuestion("Which gas do green plants take in from the atmosphere during daytime food making?");
                    q.setOption1("Carbon Dioxide");
                    q.setOption2("Oxygen");
                    q.setOption3("Nitrogen");
                    q.setOption4("Helium");
                    q.setCorrectAnswer("Carbon Dioxide");
                    q.setExplanation("Plants take in CO2 through tiny pores called stomata and release Oxygen.");
                } else if (i == 4) {
                    q.setQuestion("True or False: Desert plants like Cactus store water in their thick fleshy stems.");
                    q.setOption1("True");
                    q.setOption2("False");
                    q.setOption3("Only in winter");
                    q.setOption4("None of these");
                    q.setCorrectAnswer("True");
                    q.setExplanation("Cactus plants adapt to dry desert climates by storing water in stems while leaves are reduced to spines.");
                } else {
                    q.setQuestion("What is the primary product created by plants during photosynthesis for energy?");
                    q.setOption1("Glucose (Sugar)");
                    q.setOption2("Salt");
                    q.setOption3("Sand");
                    q.setOption4("Clay");
                    q.setCorrectAnswer("Glucose (Sugar)");
                    q.setExplanation("Glucose is the simple carbohydrate sugar that provides energy for plant growth.");
                }
            } else if (topic.toLowerCase().contains("math") || topic.toLowerCase().contains("fraction") || topic.toLowerCase().contains("number")) {
                if (i == 1) {
                    q.setQuestion("If a farmer divides a 12-acre field into 4 equal plots, how many acres is each plot?");
                    q.setOption1("2 acres");
                    q.setOption2("3 acres");
                    q.setOption3("4 acres");
                    q.setOption4("6 acres");
                    q.setCorrectAnswer("3 acres");
                    q.setExplanation("12 divided by 4 equals 3 acres per plot.");
                } else if (i == 2) {
                    q.setQuestion("What is the simplest fraction equivalent to 2/4?");
                    q.setOption1("1/4");
                    q.setOption2("1/2");
                    q.setOption3("3/4");
                    q.setOption4("2/2");
                    q.setCorrectAnswer("1/2");
                    q.setExplanation("Dividing both numerator and denominator by 2 gives 1/2.");
                } else if (i == 3) {
                    q.setQuestion("What is 25 x 4?");
                    q.setOption1("75");
                    q.setOption2("100");
                    q.setOption3("125");
                    q.setOption4("150");
                    q.setCorrectAnswer("100");
                    q.setExplanation("4 groups of 25 equal 100.");
                } else if (i == 4) {
                    q.setQuestion("Which of these geometric shapes has exactly 3 sides and 3 angles?");
                    q.setOption1("Square");
                    q.setOption2("Triangle");
                    q.setOption3("Circle");
                    q.setOption4("Rectangle");
                    q.setCorrectAnswer("Triangle");
                    q.setExplanation("A triangle is a 3-sided polygon with internal angles adding up to 180 degrees.");
                } else {
                    q.setQuestion("What is the perimeter of a square whose side is 5 cm?");
                    q.setOption1("10 cm");
                    q.setOption2("15 cm");
                    q.setOption3("20 cm");
                    q.setOption4("25 cm");
                    q.setCorrectAnswer("20 cm");
                    q.setExplanation("Perimeter of a square = 4 x side = 4 x 5 = 20 cm.");
                }
            } else {
                // General Topic
                q.setQuestion("Question " + i + " on " + topic + ": Which statement best describes the fundamental concept?");
                q.setOption1("It helps us understand nature and our environment");
                q.setOption2("It is only used in heavy industrial machines");
                q.setOption3("It has no application in daily village life");
                q.setOption4("It changes every single hour randomly");
                q.setCorrectAnswer("It helps us understand nature and our environment");
                q.setExplanation("Foundational concepts in " + topic + " allow us to solve real-world problems systematically.");
            }

            list.add(q);
        }

        return list;
    }
}
