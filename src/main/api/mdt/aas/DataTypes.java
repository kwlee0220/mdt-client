package mdt.aas;

import java.math.BigDecimal;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;

import com.fasterxml.jackson.core.io.BigDecimalParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.collect.Maps;

import utils.DataUtils;
import utils.Instants;
import utils.LocalDateTimes;
import utils.LocalTimes;
import utils.Split;
import utils.json.JacksonDeserializationException;
import utils.json.JsonScalars;

import mdt.model.ModelGenerationException;


/**
 * AAS({@code xs:*}) 데이터 타입 레지스트리이자 정적 팩토리 모음이다.
 * <p>
 * AAS 모델에서 사용하는 XSD 데이터 타입({@code xs:string}, {@code xs:int}, {@code xs:dateTime} 등)을
 * 표현하는 {@link DataType} 싱글턴들을 상수 필드로 제공하고, 다양한 키(AAS4J {@link DataTypeDefXsd},
 * 타입 이름, Java 클래스, Java 객체)로부터 해당 {@link DataType}을 조회하는 정적 메소드를 제공한다.
 * <p>
 * 각 {@link DataType}은 값 문자열({@code xs:*} 표기) · JDBC 객체 · Json 노드 사이의 상호 변환을 담당한다.
 * 이 클래스는 인스턴스화할 수 없는 유틸리티 클래스이다.
 *
 * @author Kang-Woo Lee (ETRI)
 */
public final class DataTypes {
	private DataTypes() {
		throw new AssertionError("Should not be called: class=" + DataTypes.class.getName());
	}

	/** {@code xs:string} 타입 싱글턴. */
	public static final StringType STRING = new StringType();
	/** {@code xs:boolean} 타입 싱글턴. */
	public static final BooleanType BOOLEAN = new BooleanType();
	/** {@code xs:short} 타입 싱글턴. */
	public static final ShortType SHORT = new ShortType();
	/** {@code xs:int} 타입 싱글턴. */
	public static final IntType INT = new IntType();
	/** {@code xs:long} 타입 싱글턴. */
	public static final LongType LONG = new LongType();
	/** {@code xs:float} 타입 싱글턴. */
	public static final FloatType FLOAT = new FloatType();
	/** {@code xs:double} 타입 싱글턴. */
	public static final DoubleType DOUBLE = new DoubleType();
	/** {@code xs:dateTime} 타입 싱글턴. */
	public static final DateTimeType DATE_TIME = new DateTimeType();
	/** {@code xs:date} 타입 싱글턴. */
	public static final DateType DATE = new DateType();
	/** {@code xs:time} 타입 싱글턴. */
	public static final TimeType TIME = new TimeType();
	/** {@code xs:duration} 타입 싱글턴. */
	public static final DurationType DURATION = new DurationType();
	/** {@code xs:decimal} 타입 싱글턴. */
	public static final DecimalType DECIMAL = new DecimalType();

	/**
	 * AAS4J의 {@link DataTypeDefXsd}에 대응하는 {@link DataType}을 반환한다.
	 *
	 * @param type	AAS4J XSD 데이터 타입.
	 * @return 대응하는 {@link DataType}. 등록되지 않은 타입이면 {@code null}.
	 */
	public static DataType<?> fromAas4jDatatype(DataTypeDefXsd type) {
		return _XSD_TO_TYPES.get(type);
	}

	/**
	 * 타입 이름으로부터 {@link DataType}을 반환한다.
	 * <p>
	 * 이름은 대소문자를 구분하며, {@code DataTypeDefXsd}의 이름(예: {@code "INT"})과
	 * {@code xs:} 식별자(예: {@code "xs:int"}) 모두를 키로 사용할 수 있다.
	 *
	 * @param name	데이터 타입 이름.
	 * @return 대응하는 {@link DataType}.
	 * @throws ModelGenerationException	이름에 해당하는 타입이 없는 경우.
	 */
	public static DataType<?> fromDataTypeName(String name) {
		DataType<?> dtype = _NAME_TO_TYPES.get(name);
		if ( dtype == null ) {
			throw new ModelGenerationException("unknown DataType name=" + name);
		}
		else {
			return dtype;
		}
	}

	/**
	 * Java 클래스에 대응하는 {@link DataType}을 반환한다.
	 *
	 * @param cls	Java 클래스(예: {@code Integer.class}).
	 * @return 대응하는 {@link DataType}. 등록되지 않은 클래스이면 {@code null}.
	 */
	public static DataType<?> fromJavaClass(Class<?> cls) {
		return _CLSSS_TO_TYPES.get(cls);
	}

	/**
	 * Java 객체의 런타임 타입으로부터 대응하는 {@link DataType}을 추론하여 반환한다.
	 * <p>
	 * 주로 JDBC 조회 결과 객체의 데이터 타입을 판별하는 데 사용한다.
	 *
	 * @param jdbcObj	데이터 타입을 판별할 객체.
	 * @return 대응하는 {@link DataType}. {@code jdbcObj}가 {@code null}이면 {@code null}.
	 * @throws IllegalArgumentException	지원하지 않는 타입의 객체인 경우.
	 */
	public static DataType<?> fromJavaObject(Object jdbcObj) {
		return switch (jdbcObj) {
			case null -> null;
			case String s -> STRING;
			case Integer i -> INT;
			case Float f -> FLOAT;
			case Double d -> DOUBLE;
			case Timestamp t -> DATE_TIME;
			case Instant i -> DATE_TIME;
			case java.sql.Date d -> DATE;
			case java.sql.Time t -> TIME;
			case Duration d -> DURATION;
			case BigDecimal b -> DECIMAL;
			case Boolean b -> BOOLEAN;
			case Long l -> LONG;
			case Short s -> SHORT;
			default -> throw new IllegalArgumentException("Unsupported JDBC object: " + jdbcObj);
		};
	}
	
	private static final DataType<?>[] _TYPES = {
		STRING, BOOLEAN, SHORT, INT, LONG, FLOAT, DOUBLE,
		DATE_TIME, DATE, TIME, DURATION, DECIMAL,
	};
	private static final Map<String,DataType<?>> _NAME_TO_TYPES = Maps.newHashMap();
	private static final Map<DataTypeDefXsd,DataType<?>> _XSD_TO_TYPES = Maps.newHashMap();
	private static final Map<Class<?>,DataType<?>> _CLSSS_TO_TYPES = Maps.newHashMap();
	static {
		for ( DataType<?> dtype: _TYPES ) {
			_XSD_TO_TYPES.put(dtype.getTypeDefXsd(), dtype);
			_NAME_TO_TYPES.put(dtype.getName(), dtype);
			_NAME_TO_TYPES.put(dtype.getId(), dtype);
			
			_CLSSS_TO_TYPES.put(dtype.getJavaClass(), dtype);
		}
		// JDBC 드라이버·utils.jdbc.SQLDataTypes.DATE가 쓰는 날짜 클래스도 xs:date로 찾는다.
		_CLSSS_TO_TYPES.put(java.sql.Date.class, DATE);
		_CLSSS_TO_TYPES.put(Date.class, DATE);
	}
	/** 지원하는 모든 {@link DataType}의 목록(불변). */
	public static final List<DataType<?>> TYPES = List.of(_TYPES);
	/** 타입 이름/{@code xs:} 식별자 → {@link DataType} 매핑(불변). */
	public static final Map<String,DataType<?>> NAME_TO_TYPES = Collections.unmodifiableMap(_NAME_TO_TYPES);
	
	// 수치·불리언의 JSON 변환은 utils.json.JsonScalars(TEXT_TOLERANT)에 맡긴다: 범위 안의 JSON 숫자, 손실 없는 실수(정수
	// 타입의 3.0), 숫자 문자열("42"), 불리언은 "true"/"false"/"1"/"0"을 받고, 값을 잃는 변환은 거부한다.
	private static final JsonScalars.Policy JSON_POLICY = JsonScalars.Policy.TEXT_TOLERANT;

	/** {@code xs:boolean} ↔ {@link Boolean} 데이터 타입. */
	public static class BooleanType extends AbstractDataType<Boolean> implements DataType<Boolean> {
		private BooleanType() {
			super("xs:boolean", DataTypeDefXsd.BOOLEAN, Boolean.class);
		}
	
		@Override
		public String toValueString(Object value) {
			// DataUtils.asBoolean()는 null을 받지 않으므로 null은 따로 처리한다.
			return (value != null) ? "" + DataUtils.asBoolean(value) : null;
		}
	
		/**
		 * {@code xs:boolean} 값 문자열을 해석한다. {@code "true"}/{@code "false"}(대소문자 무관)와 XSD가 허용하는
		 * {@code "1"}/{@code "0"}만 받는다. 빈 문자열은 {@code null}이다.
		 *
		 * @throws IllegalArgumentException	그 밖의 문자열인 경우.
		 */
		@Override
		public Boolean parseValueString(String str) {
			if ( str == null || str.isEmpty() ) {
				return null;
			}
			String trimmed = str.trim();
			if ( trimmed.equalsIgnoreCase("true") || trimmed.equals("1") ) {
				return true;
			}
			if ( trimmed.equalsIgnoreCase("false") || trimmed.equals("0") ) {
				return false;
			}
			throw new IllegalArgumentException("Invalid string (not xs:boolean string): " + str);
		}

		@Override
		public Boolean toJdbcObject(Boolean value) {
			return value;
		}

		@Override
		public Boolean fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asBoolean(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Boolean value) {
			return value;
		}

		@Override
		protected Boolean convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toBoolean(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:dateTime} ↔ {@link Instant} 데이터 타입. 타임존이 없는 문자열은 시스템 기본 타임존으로 해석한다. */
	public static class DateTimeType extends AbstractDataType<Instant> implements DataType<Instant> {
		private static final Pattern TZ_PATTERN = Pattern.compile(".*([Zz]|[+-]\\d{2}:\\d{2})(\\[.+])?$");

		private DateTimeType() {
			super("xs:dateTime", DataTypeDefXsd.DATE_TIME, Instant.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			if ( obj == null ) {
				return null;
			}
			
			LocalDateTime ldt = LocalDateTimes.from(obj, ZoneId.systemDefault());
			if ( ldt == null ) {
				// 빈 문자열
				return null;
			}
			String ldtStr = ldt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
			if ( ldtStr.indexOf('.') >= 0 ) {
				Split split = Split.splitLast(ldtStr, ":");
				String tail = split.tail().get();
				
				int end = Math.min(tail.indexOf('.') + 4, tail.length());
				String formatted = tail.substring(0, end);
				return String.format("%s:%s", split.head(), formatted);
			}
			else {
				return ldtStr;
			}
		}
	
		@Override
		public Instant parseValueString(String str) {
			if ( str == null || str.trim().length() == 0 ) {
				return null;
			}
			
		    if (TZ_PATTERN.matcher(str).matches()) {
		        return ZonedDateTime.parse(str).toInstant();
		    }
		    else {
		    	LocalDateTime ldt = LocalDateTime.parse(str);
				return ldt.toInstant(ZoneOffset.systemDefault().getRules().getOffset(ldt));
		    }
		}

		@Override
		public Timestamp toJdbcObject(Instant value) {
			return (value != null) ? Timestamp.from(value) : null;
		}

		@Override
		public Instant fromJdbcObject(Object jdbcObj) {
			return Instants.from(jdbcObj, ZoneId.systemDefault());
		}
	}

	/** {@code xs:duration} ↔ {@link Duration} 데이터 타입. JDBC에는 밀리초 단위 {@code long}으로 저장한다. */
	public static class DurationType extends AbstractDataType<Duration> implements DataType<Duration> {
		private DurationType() {
			super("xs:duration", DataTypeDefXsd.DURATION, Duration.class);
		}
	
		/**
		 * {@link Duration} 값을 ISO-8601 표기 문자열로 변환한다.
		 *
		 * @param value	변환할 {@link Duration}. {@code null}이면 {@code null}을 반환한다.
		 * @return ISO-8601 표기 문자열(예: {@code "PT1H30M"}) 또는 {@code null}.
		 */
		public String toString(Duration value) {
			return (value != null) ? value.toString() : null;
		}
	
		@Override
		public String toValueString(Object value) {
			return (value != null) ? ((Duration)value).toString() : null;
		}
	
		@Override
		public Duration parseValueString(String str) {
			return (str != null && str.trim().length() > 0) ? Duration.parse(str) : null;
		}

		/**
		 * {@link Duration} 값을 초 단위 실수로 변환한다(밀리초 정밀도, 예: 1.5초 → {@code 1.5}).
		 *
		 * @param value	변환할 {@link Duration}. {@code null}이면 {@code null}을 반환한다.
		 * @return 초 단위 값 또는 {@code null}.
		 */
		@Override
		public Double toJdbcObject(Duration value) {
			return (value != null) ? value.toMillis() / 1000.0 : null;
		}

		/**
		 * JDBC 값을 {@link Duration}으로 변환한다.
		 * <p>
		 * 숫자는 정수·실수 모두 초 단위로 해석하고(실수는 밀리초까지 반올림), 문자열은 ISO-8601 표기
		 * (예: {@code "PT1.5S"})로 해석한다.
		 *
		 * @param jdbcObj	변환할 값. {@code null}이면 {@code null}을 반환한다.
		 * @return 변환된 {@link Duration} 또는 {@code null}.
		 * @throws IllegalArgumentException	지원하지 않는 타입의 값인 경우.
		 */
		@Override
		public Duration fromJdbcObject(Object jdbcObj) {
			if ( jdbcObj == null ) {
				return null;
			}
			if ( jdbcObj instanceof Duration dur ) {
				return dur;
			}
			else if ( jdbcObj instanceof Long longv ) {
				return Duration.ofSeconds(longv);
			}
			else if ( jdbcObj instanceof Integer intv ) {
				return Duration.ofSeconds(intv.longValue());
			}
			else if ( jdbcObj instanceof Double dbv ) {
				long millis = Math.round(dbv.doubleValue() * 1000);
				return Duration.ofMillis(millis);
			}
			else if ( jdbcObj instanceof Float fltv ) {
				long millis = Math.round(fltv.floatValue() * 1000);
				return Duration.ofMillis(millis);
			}
			else if ( jdbcObj instanceof String str ) {
				return parseValueString(str);
			}
			else {
				throw new IllegalArgumentException("Invalid Duration value: " + jdbcObj);
			}
		}
	}

	/**
	 * {@code xs:date} ↔ {@link LocalDate} 데이터 타입. 값 문자열은 ISO 날짜({@code "yyyy-MM-dd"})이다.
	 * <p>
	 * 값 문자열을 읽을 때 시간대 접미사({@code "2026-10-28Z"}, {@code "2026-10-28+09:00"})는 받되 버리고, 날짜 뒤에 다른
	 * 문자가 있으면 거부한다. 빈 문자열은 {@code null}이다. JDBC로는 {@link java.sql.Date}로 쓴다. 날짜가 아닌 시각 객체
	 * ({@link Timestamp}, {@link java.util.Date}, {@link Instant})는 JVM 기본 시간대의 날짜로 바꾼다.
	 */
	public static class DateType extends AbstractDataType<LocalDate> implements DataType<LocalDate> {
		private DateType() {
			super("xs:date", DataTypeDefXsd.DATE, LocalDate.class);
		}

		@Override
		public String toValueString(Object obj) {
			LocalDate date = toLocalDate(obj);
			return (date != null) ? DateTimeFormatter.ISO_LOCAL_DATE.format(date) : null;
		}

		@Override
		public LocalDate parseValueString(String str) {
			if ( str == null || str.isBlank() ) {
				return null;
			}
			try {
				return LocalDate.from(DateTimeFormatter.ISO_DATE.parse(str.trim()));
			}
			catch ( DateTimeParseException e ) {
				throw new IllegalArgumentException("Invalid string (not xs:date string): " + str, e);
			}
		}

		@Override
		public java.sql.Date toJdbcObject(LocalDate value) {
			return (value != null) ? java.sql.Date.valueOf(value) : null;
		}

		@Override
		public LocalDate fromJdbcObject(Object jdbcObj) {
			return (jdbcObj instanceof String str) ? parseValueString(str) : toLocalDate(jdbcObj);
		}
		
		private static LocalDate toLocalDate(Object obj) {
			return switch ( obj ) {
				case null -> null;
				case LocalDate ld -> ld;
				case java.sql.Date d -> d.toLocalDate();
				case Timestamp ts -> ts.toLocalDateTime().toLocalDate();
				case java.util.Date d -> d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
				case LocalDateTime ldt -> ldt.toLocalDate();
				case Instant inst -> inst.atZone(ZoneId.systemDefault()).toLocalDate();
				default -> throw new IllegalArgumentException("Not a date object: " + obj);
			};
		}
	}

	/** {@code xs:float} ↔ {@link Float} 데이터 타입. */
	public static class FloatType extends AbstractDataType<Float> implements DataType<Float> {
		private FloatType() {
			super("xs:float", DataTypeDefXsd.FLOAT, Float.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			// DataUtils.asFloat()는 null을 받지 않으므로 null은 따로 처리한다.
			return (obj != null) ? "" + DataUtils.asFloat(obj) : null;
		}
	
		@Override
		public Float parseValueString(String str) {
			return switch (str) {
				case null -> null;
				case "" -> null;
				default -> Float.parseFloat(str);
			};
		}

		@Override
		public Float toJdbcObject(Float value) {
			return value;
		}

		@Override
		public Float fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asFloat(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Float value) {
			return value;
		}

		@Override
		protected Float convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toFloat(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:int} ↔ {@link Integer} 데이터 타입. */
	public static class IntType extends AbstractDataType<Integer> implements DataType<Integer> {
		private IntType() {
			super("xs:int", DataTypeDefXsd.INT, Integer.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			// DataUtils.asInt()는 null을 받지 않으므로 null은 따로 처리한다.
			return (obj != null) ? "" + DataUtils.asInt(obj) : null;
		}
	
		@Override
		public Integer parseValueString(String str) {
			return switch (str) {
				case null -> null;
				case "" -> null;
				default -> Integer.parseInt(str);
			};
		}

		@Override
		public Integer toJdbcObject(Integer value) {
			return value;
		}

		@Override
		public Integer fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asInt(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Integer value) {
			return value;
		}

		@Override
		protected Integer convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toInt(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:long} ↔ {@link Long} 데이터 타입. */
	public static class LongType extends AbstractDataType<Long> implements DataType<Long> {
		private LongType() {
			super("xs:long", DataTypeDefXsd.LONG, Long.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			// DataUtils.asLong()는 null을 받지 않으므로 null은 따로 처리한다.
			return (obj != null) ? "" + DataUtils.asLong(obj) : null;
		}
	
		@Override
		public Long parseValueString(String str) {
			return switch (str) {
				case null -> null;
				case "" -> null;
				default -> Long.parseLong(str);
			};
		}

		@Override
		public Long toJdbcObject(Long value) {
			return value;
		}

		@Override
		public Long fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asLong(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Long value) {
			return value;
		}

		@Override
		protected Long convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toLong(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:short} ↔ {@link Short} 데이터 타입. */
	public static class ShortType extends AbstractDataType<Short> implements DataType<Short> {
		private ShortType() {
			super("xs:short", DataTypeDefXsd.SHORT, Short.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			// DataUtils.asShort()는 null을 받지 않으므로 null은 따로 처리한다.
			return (obj != null) ? "" + DataUtils.asShort(obj) : null;
		}
	
		@Override
		public Short parseValueString(String str) {
			return switch (str) {
				case null -> null;
				case "" -> null;
				default -> Short.parseShort(str);
			};
		}

		@Override
		public Short toJdbcObject(Short value) {
			return value;
		}

		@Override
		public Short fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asShort(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Short value) {
			return value;
		}

		@Override
		protected Short convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toShort(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:double} ↔ {@link Double} 데이터 타입. */
	public static class DoubleType extends AbstractDataType<Double> implements DataType<Double> {
		private DoubleType() {
			super("xs:double", DataTypeDefXsd.DOUBLE, Double.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			// DataUtils.asDouble()는 null을 받지 않으므로 null은 따로 처리한다.
			return (obj != null) ? "" + DataUtils.asDouble(obj) : null;
		}
	
		@Override
		public Double parseValueString(String str) {
			return switch (str) {
				case null -> null;
				case "" -> null;
				default -> Double.parseDouble(str);
			};
		}

		@Override
		public Double toJdbcObject(Double value) {
			return value;
		}

		@Override
		public Double fromJdbcObject(Object jdbcObj) {
			return (jdbcObj != null) ? DataUtils.asDouble(jdbcObj) : null;
		}

		@Override
		public Object toJsonObject(Double value) {
			return value;
		}

		@Override
		protected Double convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			return JsonScalars.toDouble(jnode, JSON_POLICY);
		}
	}

	/** {@code xs:string} ↔ {@link String} 데이터 타입. */
	public static class StringType extends AbstractDataType<String> implements DataType<String> {
		private StringType() {
			super("xs:string", DataTypeDefXsd.STRING, String.class);
		}
	
		@Override
		public String toValueString(Object value) {
			return (value != null) ? value.toString() : null;
		}
	
		@Override
		public String parseValueString(String str) {
			return str;
		}

		@Override
		public String toJdbcObject(String value) {
			return value;
		}

		@Override
		public String fromJdbcObject(Object jdbcObj) {
			return DataUtils.asString(jdbcObj);
		}

		@Override
		public Object toJsonObject(String value) {
			return value;
		}

		/**
		 * 문자열은 그대로, 그 밖의 노드는 JSON 텍스트로 받는다(예: {@code 1} → {@code "1"}, 객체 → {@code "{...}"}).
		 * <p>
		 * 다른 타입과 달리 객체·배열도 거부하지 않는다. RPC 태스크가 서버의 출력 JSON(객체일 수 있음)을 문자열 속성에
		 * 담는 경로가 있기 때문이다.
		 */
		@Override
		protected String convertJsonNode(JsonNode jnode) {
			return jnode.isTextual() ? jnode.textValue() : jnode.toString();
		}
	}

	/**
	 * {@code xs:time} ↔ {@link LocalTime} 데이터 타입.
	 * <p>
	 * 값 문자열은 24시간제의 {@code HH:mm:ss} 형식이며, 초 이하가 있으면 {@code HH:mm:ss.SSS}처럼 소수로 붙는다
	 * ({@link DateTimeFormatter#ISO_LOCAL_TIME}). 시간대 오프셋({@code Z}, {@code +09:00} 등)이 붙은 문자열은
	 * {@link LocalTime}으로 나타낼 수 없으므로 받지 않는다.
	 */
	public static class TimeType extends AbstractDataType<LocalTime> implements DataType<LocalTime> {
		private TimeType() {
			super("xs:time", DataTypeDefXsd.TIME, LocalTime.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			LocalTime time = LocalTimes.from(obj, ZoneId.systemDefault());
			return (time != null) ? DateTimeFormatter.ISO_LOCAL_TIME.format(time) : null;
		}
	
		@Override
		public LocalTime parseValueString(String str) {
			if ( str == null || str.isBlank() ) {
				return null;
			}
			try {
				return LocalTime.parse(str.trim(), DateTimeFormatter.ISO_LOCAL_TIME);
			}
			catch ( DateTimeParseException e ) {
				throw new IllegalArgumentException("Invalid string (not xs:time string): " + str, e);
			}
		}

		@Override
		public java.sql.Time toJdbcObject(LocalTime value) {
			return (value != null) ? Time.valueOf(value) : null;
		}

		@Override
		public LocalTime fromJdbcObject(Object jdbcObj) {
			return LocalTimes.from(jdbcObj, ZoneId.systemDefault());
		}
	}

	/** {@code xs:decimal} ↔ {@link BigDecimal} 데이터 타입. 정밀도 보존을 위해 {@link BigDecimal}로 직접 처리한다. */
	public static class DecimalType extends AbstractDataType<BigDecimal> implements DataType<BigDecimal> {
		private DecimalType() {
			super("xs:decimal", DataTypeDefXsd.DECIMAL, BigDecimal.class);
		}
	
		@Override
		public String toValueString(Object obj) {
			if ( obj == null ) {
				return null;
			}

			BigDecimal value = (obj instanceof BigDecimal bd) ? bd : BigDecimalParser.parse(obj.toString());
			return value.toPlainString();
		}

		@Override
		public BigDecimal parseValueString(String str) {
			return (str != null) ? BigDecimalParser.parse(str) : null;
		}

		@Override
		protected BigDecimal convertJsonNode(JsonNode jnode) throws JacksonDeserializationException {
			// 공유 매퍼는 JSON 실수를 double로 읽으므로, 그보다 높은 정밀도가 필요한 값은 JSON 문자열로 보낸다.
			return JsonScalars.toDecimal(jnode, JSON_POLICY);
		}

		@Override
		public BigDecimal toJdbcObject(BigDecimal value) {
			return value;
		}

		@Override
		public BigDecimal fromJdbcObject(Object jdbcObj) {
			if ( jdbcObj == null ) {
				return null;
			}
			else if ( jdbcObj instanceof BigDecimal decimal ) {
				return decimal;
			}
			else {
				return BigDecimalParser.parse(jdbcObj.toString());
			}
		}
	}
}
