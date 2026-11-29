package com.example.data

import com.example.data.model.ExamDeck
import com.example.data.model.ExamQuestion

data class BuiltInExam(
    val id: String,
    val title: String,
    val subject: String,
    val durationMinutes: Int,
    val questions: List<ExamQuestion>,
)

data class WordSearchCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val words: List<String>,
)

object StarterStudyContent {

    val builtInExams: List<BuiltInExam> = listOf(
        BuiltInExam(
            id = "builtin_math",
            title = "Álgebra y Cálculo Inicial",
            subject = "Matemáticas",
            durationMinutes = 10,
            questions = listOf(
                ExamQuestion(
                    id = "m1",
                    prompt = "¿Cuál es la derivada de f(x) = 3x² + 5x - 2?",
                    options = listOf("6x + 5", "3x + 5", "6x² + 5", "x³ + 5x"),
                    correctIndex = 0,
                    explanation = "Aplicando la regla de la potencia: d/dx(3x²) = 6x, d/dx(5x) = 5 y la constante se anula.",
                ),
                ExamQuestion(
                    id = "m2",
                    prompt = "Si 2x - 7 = 11, ¿qué valor toma x?",
                    options = listOf("2", "7", "9", "18"),
                    correctIndex = 2,
                    explanation = "Sumando 7 a ambos lados queda 2x = 18; al dividir entre 2 se obtiene x = 9.",
                ),
                ExamQuestion(
                    id = "m3",
                    prompt = "¿Cuál es el área de un triángulo rectángulo de base 8 cm y altura 5 cm?",
                    options = listOf("13 cm²", "20 cm²", "40 cm²", "26 cm²"),
                    correctIndex = 1,
                    explanation = "El área del triángulo es (base × altura) / 2 = (8 × 5) / 2 = 20 cm².",
                ),
                ExamQuestion(
                    id = "m4",
                    prompt = "¿Cuánto vale log₁₀(1000)?",
                    options = listOf("2", "3", "10", "100"),
                    correctIndex = 1,
                    explanation = "10 elevado a la potencia 3 es igual a 1000, por lo que log₁₀(1000) = 3.",
                ),
                ExamQuestion(
                    id = "m5",
                    prompt = "¿Qué representa el discriminante (b² - 4ac) cuando es igual a cero en una ecuación cuadrática?",
                    options = listOf(
                        "Dos raíces reales distintas",
                        "Ninguna raíz real",
                        "Una única raíz real doble",
                        "Infinitas soluciones",
                    ),
                    correctIndex = 2,
                    explanation = "Cuando b² - 4ac = 0, la parábola toca el eje X en un único vértice (raíz doble).",
                ),
            ),
        ),
        BuiltInExam(
            id = "builtin_bio",
            title = "Biología Celular y Genética",
            subject = "Biología",
            durationMinutes = 8,
            questions = listOf(
                ExamQuestion(
                    id = "b1",
                    prompt = "¿Qué orgánulo celular es responsable principal de generar ATP mediante respiración aerobia?",
                    options = listOf("Lisosoma", "Mitocondria", "Aparato de Golgi", "Peroxisoma"),
                    correctIndex = 1,
                    explanation = "La mitocondria alberga el ciclo de Krebs y la fosforilación oxidativa para sintetizar ATP.",
                ),
                ExamQuestion(
                    id = "b2",
                    prompt = "En el ADN, ¿con qué base nitrogenada se empareja siempre la Adenina (A)?",
                    options = listOf("Citosina (C)", "Guanina (G)", "Uracilo (U)", "Timina (T)"),
                    correctIndex = 3,
                    explanation = "En el ADN bicatenario, Adenina se une a Timina mediante dos puentes de hidrógeno.",
                ),
                ExamQuestion(
                    id = "b3",
                    prompt = "¿En qué fase de la mitosis se alinean los cromosomas en el plano ecuatorial de la célula?",
                    options = listOf("Profase", "Metafase", "Anafase", "Telofase"),
                    correctIndex = 1,
                    explanation = "Durante la metafase los husos mitóticos ubican los cromosomas en la placa ecuatorial.",
                ),
                ExamQuestion(
                    id = "b4",
                    prompt = "¿Qué tipo de transporte celular mueve agua a través de una membrana semipermeable sin gasto de ATP?",
                    options = listOf("Ósmosis", "Endocitosis", "Bomba sodio-potasio", "Exocitosis"),
                    correctIndex = 0,
                    explanation = "La ósmosis es difusión pasiva de agua desde menor hacia mayor concentración de solutos.",
                ),
                ExamQuestion(
                    id = "b5",
                    prompt = "¿Cuál es la función directa de los ribosomas?",
                    options = listOf(
                        "Replicar el ADN nuclear",
                        "Sintetizar proteínas a partir de ARNm",
                        "Degradar lípidos complejos",
                        "Almacenar calcio intracelular",
                    ),
                    correctIndex = 1,
                    explanation = "Los ribosomas traducen los codones del ARN mensajero para ensamblar cadenas polipeptídicas.",
                ),
            ),
        ),
        BuiltInExam(
            id = "builtin_history",
            title = "Historia Universal Moderna",
            subject = "Historia",
            durationMinutes = 8,
            questions = listOf(
                ExamQuestion(
                    id = "h1",
                    prompt = "¿En qué año comenzó la Revolución Francesa con la toma de la Bastilla?",
                    options = listOf("1776", "1789", "1815", "1848"),
                    correctIndex = 1,
                    explanation = "El 14 de julio de 1789 marcó el inicio simbólico de la Revolución Francesa.",
                ),
                ExamQuestion(
                    id = "h2",
                    prompt = "¿Qué invento de James Watt impulsó de forma decisiva la Primera Revolución Industrial?",
                    options = listOf(
                        "El telégrafo eléctrico",
                        "La máquina de vapor perfeccionada",
                        "El motor de combustión interna",
                        "La imprenta de tipos móviles",
                    ),
                    correctIndex = 1,
                    explanation = "La máquina de vapor de condensador separado (1769) mecanizó fábricas, minas y transportes.",
                ),
                ExamQuestion(
                    id = "h3",
                    prompt = "¿Qué documento proclamó la igualdad jurídica de los ciudadanos en Francia en 1789?",
                    options = listOf(
                        "La Carta Magna",
                        "El Tratado de Westfalia",
                        "La Declaración de los Derechos del Hombre y del Ciudadano",
                        "El Edicto de Nantes",
                    ),
                    correctIndex = 2,
                    explanation = "Aprobada por la Asamblea Nacional Constituyente en agosto de 1789.",
                ),
                ExamQuestion(
                    id = "h4",
                    prompt = "¿Cuál fue la consecuencia principal de la caída del Muro de Berlín en 1989?",
                    options = listOf(
                        "Inicio de la Primera Guerra Mundial",
                        "Reunificación alemana y fin simbólico de la Guerra Fría",
                        "Creación de la Sociedad de Naciones",
                        "Inicio de la Revolución Industrial en Europa",
                    ),
                    correctIndex = 1,
                    explanation = "Abrió el camino a la reunificación de Alemania en 1990 y al colapso del bloque soviético.",
                ),
            ),
        ),
        BuiltInExam(
            id = "builtin_lang",
            title = "Lengua, Ortografía y Redacción",
            subject = "Lengua",
            durationMinutes = 7,
            questions = listOf(
                ExamQuestion(
                    id = "l1",
                    prompt = "¿Cuál de las siguientes palabras es esdrújula y lleva tilde obligatoria?",
                    options = listOf("Canción", "Árbol", "Brújula", "Reloj"),
                    correctIndex = 2,
                    explanation = "Brú-ju-la tiene la sílaba tónica en la antepenúltima sílaba; todas las esdrújulas se tildan.",
                ),
                ExamQuestion(
                    id = "l2",
                    prompt = "¿Qué figura literaria consiste en atribuir cualidades humanas a objetos inanimados o animales?",
                    options = listOf("Hipérbole", "Prosopopeya o personificación", "Metonimia", "Anáfora"),
                    correctIndex = 1,
                    explanation = "La prosopopeya otorga acciones o sentimientos humanos a seres que no lo son.",
                ),
                ExamQuestion(
                    id = "l3",
                    prompt = "En la oración 'Los estudiantes entregaron el proyecto a tiempo', ¿cuál es el objeto directo?",
                    options = listOf("Los estudiantes", "entregaron", "el proyecto", "a tiempo"),
                    correctIndex = 2,
                    explanation = "'El proyecto' responde a ¿qué entregaron? y puede sustituirse por 'lo' ('lo entregaron').",
                ),
                ExamQuestion(
                    id = "l4",
                    prompt = "¿Cuál forma es correcta para expresar causa?",
                    options = listOf(
                        "Por que no estudié",
                        "Porqué no estudié",
                        "Porque no estudié",
                        "Por qué no estudié",
                    ),
                    correctIndex = 2,
                    explanation = "'Porque' (junto y sin tilde) es conjunción causal que introduce una explicación.",
                ),
            ),
        ),
    )

    val wordSearchCategories: List<WordSearchCategory> = listOf(
        WordSearchCategory(
            id = "ws_bio",
            title = "Ciencias y Biología",
            subtitle = "Conceptos clave de laboratorio y célula",
            words = listOf("CELULA", "GENOMA", "ATOMO", "ENZIMA", "OSMOSIS", "MITOSIS", "NEURONA", "TEJIDO"),
        ),
        WordSearchCategory(
            id = "ws_math",
            title = "Matemáticas y Lógica",
            subtitle = "Términos esenciales de cálculo y álgebra",
            words = listOf("ALGEBRA", "VECTOR", "MATRIZ", "ANGULO", "DERIVADA", "PRIMO", "RADIO", "FUNCION"),
        ),
        WordSearchCategory(
            id = "ws_hist",
            title = "Historia y Cultura",
            subtitle = "Vocabulario histórico y geográfico",
            words = listOf("IMPERIO", "SENADO", "TRATADO", "REFORMA", "ATLAS", "COLONIA", "CRONICA", "CULTURA"),
        ),
        WordSearchCategory(
            id = "ws_tech",
            title = "Tecnología y Estudio",
            subtitle = "Herramientas digitales y métodos de enfoque",
            words = listOf("CODIGO", "DATOS", "ALGORITMO", "MEMORIA", "RESUMEN", "METODO", "LECTURA", "EXAMEN"),
        ),
    )

    fun BuiltInExam.toExamDeck(): ExamDeck = ExamDeck(
        id = id,
        title = title,
        subject = subject,
        durationMinutes = durationMinutes.toLong(),
    )
}
